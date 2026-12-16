param(
  [switch]$ValidateConfig,
  [switch]$ShowDriftWarnings,
  [switch]$RequireDocker,
  [switch]$CheckRunning,
  [string]$EnvFile = $(if (Test-Path "compose.local.env") { "compose.local.env" } else { "compose.local.env.example" })
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$Failures = New-Object System.Collections.Generic.List[string]
$Warnings = New-Object System.Collections.Generic.List[string]

function Resolve-RepoPath {
  param([Parameter(Mandatory = $true)][string]$Path)
  return Join-Path $RepoRoot $Path
}

function Add-Failure {
  param([Parameter(Mandatory = $true)][string]$Message)
  $Failures.Add($Message)
}

function Add-Warning {
  param([Parameter(Mandatory = $true)][string]$Message)
  $Warnings.Add($Message)
}

function Assert-PathExists {
  param([Parameter(Mandatory = $true)][string]$Path)
  if (-not (Test-Path (Resolve-RepoPath $Path))) {
    Add-Failure "Missing required path: $Path"
  }
}

function Assert-TextContains {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string[]]$Terms
  )

  $resolved = Resolve-RepoPath $Path
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing text file: $Path"
    return
  }

  $content = Get-Content -Raw -Path $resolved
  foreach ($term in $Terms) {
    if ($content -notmatch [regex]::Escape($term)) {
      Add-Failure "$Path must contain '$term'"
    }
  }
}

function Assert-EnvExampleKeys {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string[]]$Keys
  )

  $resolved = Resolve-RepoPath $Path
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing env example: $Path"
    return
  }

  $content = Get-Content -Raw -Path $resolved
  foreach ($key in $Keys) {
    if ($content -notmatch "(?m)^$([regex]::Escape($key))=") {
      Add-Failure "$Path missing env key: $key"
    }
  }
}

function Test-EnvFileDrift {
  param(
    [Parameter(Mandatory = $true)][string]$ActualPath,
    [Parameter(Mandatory = $true)][string]$ExamplePath,
    [Parameter(Mandatory = $true)][string[]]$Keys
  )

  $actualResolved = Resolve-RepoPath $ActualPath
  $exampleResolved = Resolve-RepoPath $ExamplePath
  if (-not (Test-Path $actualResolved) -or -not (Test-Path $exampleResolved)) {
    return
  }

  $actualContent = Get-Content -Raw -Path $actualResolved
  foreach ($key in $Keys) {
    if ($actualContent -notmatch "(?m)^$([regex]::Escape($key))=") {
      Add-Warning "$ActualPath does not define $key; compose default or $ExamplePath will document the expected value."
    }
  }
}

function Assert-UserDirectoryToken {
  param([string]$SelectedEnvFile)
  $token = $env:USER_DIRECTORY_INTERNAL_API_TOKEN
  if ([string]::IsNullOrWhiteSpace($token)) {
    $path = Resolve-RepoPath $SelectedEnvFile
    if (Test-Path $path) {
      $line = Get-Content $path | Where-Object { $_ -match '^USER_DIRECTORY_INTERNAL_API_TOKEN=' } | Select-Object -Last 1
      if ($line) { $token = ($line -split '=', 2)[1].Trim().Trim('"').Trim("'") }
    }
  }
  if ([string]::IsNullOrWhiteSpace($token)) {
    Add-Failure "USER_DIRECTORY_INTERNAL_API_TOKEN must be nonempty for ticket recipient lookup; configure the same dedicated token in backend and ticket-service."
  }
}

function Invoke-WithSafeDockerConfig {
  param([Parameter(Mandatory = $true)][scriptblock]$Command)

  $previousDockerConfig = $env:DOCKER_CONFIG
  $usingTemporaryDockerConfig = [string]::IsNullOrWhiteSpace($previousDockerConfig)
  if ($usingTemporaryDockerConfig) {
    $safeDockerConfig = Join-Path ([System.IO.Path]::GetTempPath()) "ticket-war-docker-config"
    New-Item -ItemType Directory -Force -Path $safeDockerConfig | Out-Null
    $env:DOCKER_CONFIG = $safeDockerConfig
  }

  try {
    & $Command
  } finally {
    if ($usingTemporaryDockerConfig) {
      Remove-Item Env:DOCKER_CONFIG -ErrorAction SilentlyContinue
    } else {
      $env:DOCKER_CONFIG = $previousDockerConfig
    }
  }
}

function Invoke-DockerComposeConfig {
  param([Parameter(Mandatory = $true)][string]$SelectedEnvFile)

  $docker = Get-Command docker -ErrorAction SilentlyContinue
  if (-not $docker) {
    if ($RequireDocker) {
      Add-Failure "Docker CLI was not found. Install Docker Desktop or unset -RequireDocker."
    } else {
      Add-Warning "Docker CLI was not found; skipped 'docker compose config'."
    }
    return
  }

  $envPath = Resolve-RepoPath $SelectedEnvFile
  if (-not (Test-Path $envPath)) {
    Add-Failure "Compose env file not found: $SelectedEnvFile"
    return
  }

  Push-Location $RepoRoot
  try {
    Invoke-WithSafeDockerConfig {
      & $docker.Source compose --env-file $envPath -f docker-compose.yml -f docker-compose.local.yml config --quiet
    }
    if ($LASTEXITCODE -ne 0) {
      Add-Failure "docker compose config failed with exit code $LASTEXITCODE"
    }
  } finally {
    Pop-Location
  }
}

function Invoke-DockerComposeRunningCheck {
  param([Parameter(Mandatory = $true)][string]$SelectedEnvFile)

  if (-not $CheckRunning) {
    return
  }

  $docker = Get-Command docker -ErrorAction SilentlyContinue
  if (-not $docker) {
    Add-Failure "Docker CLI was not found; cannot run -CheckRunning."
    return
  }

  $envPath = Resolve-RepoPath $SelectedEnvFile
  Push-Location $RepoRoot
  try {
    $services = @("postgres", "redis", "backend", "notification-service", "reporting-service", "payment-service", "reservation-service", "ticket-service", "frontend", "gateway")
    foreach ($service in $services) {
      $status =
          Invoke-WithSafeDockerConfig {
            & $docker.Source compose --env-file $envPath -f docker-compose.yml -f docker-compose.local.yml ps --status running --services $service
          }
      if ($LASTEXITCODE -ne 0 -or ($status -notcontains $service)) {
        Add-Failure "Compose service is not running: $service"
      }
    }
  } finally {
    Pop-Location
  }
}

Write-Host "MSA local compose readiness check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"
Write-Host "Env file: $EnvFile"

Assert-PathExists "docker-compose.yml"
Assert-PathExists "docker-compose.local.yml"
Assert-PathExists "compose.local.env.example"
Assert-PathExists "compose.ecr.env.example"
Assert-PathExists "docs/msa-local-docker-compose-v1.md"

$requiredEnvKeys = @(
  "COMPOSE_PROJECT_NAME",
  "COMPOSE_NETWORK_NAME",
  "FRONTEND_PORT",
  "BACKEND_PORT",
  "GATEWAY_BIND_ADDRESS",
  "GATEWAY_PORT",
  "POSTGRES_PORT",
  "REDIS_PUBLISHED_PORT",
  "NOTIFICATION_SERVICE_IMAGE",
  "REPORTING_SERVICE_IMAGE",
  "PAYMENT_SERVICE_IMAGE",
  "RESERVATION_SERVICE_IMAGE",
  "TICKET_SERVICE_IMAGE",
  "NOTIFICATION_INTERNAL_API_TOKEN",
  "NOTIFICATION_INTERNAL_API_TOKEN_HEADER",
  "REPORTING_INTERNAL_API_TOKEN",
  "REPORTING_INTERNAL_API_TOKEN_HEADER",
  "PAYMENT_INTERNAL_API_TOKEN",
  "PAYMENT_INTERNAL_API_TOKEN_HEADER",
  "RESERVATION_INTERNAL_API_TOKEN",
  "RESERVATION_INTERNAL_API_TOKEN_HEADER",
  "TICKET_INTERNAL_API_TOKEN",
  "TICKET_INTERNAL_API_TOKEN_HEADER",
  "USER_DIRECTORY_BASE_URL",
  "USER_DIRECTORY_INTERNAL_API_TOKEN",
  "USER_DIRECTORY_INTERNAL_API_TOKEN_HEADER",
  "USER_DIRECTORY_TIMEOUT",
  "DB_HOST",
  "REDIS_HOST",
  "REDIS_SSL_ENABLED",
  "JWT_SECRET",
  "TRAFFIC_QUEUE_TOKEN_SECRET",
  "PAYMENT_WEBHOOK_SECRET",
  "PAYMENT_CHECKOUT_TOKEN_SECRET",
  "TICKET_QR_SECRET",
  "NOTIFICATION_EMAIL_ENABLED",
  "NOTIFICATION_SMS_ENABLED",
  "NOTIFICATION_REQUEST_OUTBOX_SCAN_MS",
  "NOTIFICATION_REQUEST_OUTBOX_BATCH_SIZE",
  "NOTIFICATION_REQUEST_OUTBOX_MAX_RETRY_COUNT",
  "NOTIFICATION_REQUEST_OUTBOX_RETRY_DELAY_SECONDS",
  "NOTIFICATION_REQUEST_OUTBOX_PROCESSING_TIMEOUT_SECONDS",
  "NOTIFICATION_BACKEND_LOCAL_OUTBOX_PROCESSING_ENABLED",
  "NOTIFICATION_BACKEND_LOCAL_DELIVERY_ENABLED",
  "REPORTING_QUERY_TIMEOUT_SECONDS",
  "REPORTING_DEFAULT_OPEN_MINUTES_BEFORE_GAME",
  "REPORTING_DEFAULT_CLOSE_MINUTES_BEFORE_GAME",
  "PAYMENT_QUERY_TIMEOUT_SECONDS",
  "RESERVATION_QUERY_TIMEOUT_SECONDS",
  "TICKET_QUERY_TIMEOUT_SECONDS",
  "NOTIFICATION_SERVICE_PORT",
  "REPORTING_SERVICE_PORT",
  "PAYMENT_SERVICE_PORT",
  "RESERVATION_SERVICE_PORT",
  "TICKET_SERVICE_PORT",
  "NOTIFICATION_SERVICE_BASE_URL",
  "REPORTING_SERVICE_BASE_URL",
  "PAYMENT_SERVICE_BASE_URL",
  "RESERVATION_SERVICE_BASE_URL",
  "TICKET_SERVICE_BASE_URL"
)

Assert-EnvExampleKeys "compose.local.env.example" $requiredEnvKeys
Assert-EnvExampleKeys "compose.ecr.env.example" $requiredEnvKeys
if ($ShowDriftWarnings) {
  Test-EnvFileDrift $EnvFile "compose.local.env.example" $requiredEnvKeys
}

Assert-TextContains "docker-compose.yml" @(
  "com.ticketwar.boundary",
  "com.ticketwar.msa-ready",
  "condition: service_healthy",
  "healthcheck:",
  "ticket-war-local",
  "BACKEND_PORT",
  "FRONTEND_PORT",
  "GATEWAY_BIND_ADDRESS",
  "GATEWAY_PORT",
  "REDIS_PUBLISHED_PORT",
  "notification-service",
  "reporting-service",
  "payment-service",
  "reservation-service",
  "ticket-service",
  "gateway"
)

Assert-TextContains "docs/msa-local-docker-compose-v1.md" @(
  "단일 backend 실행 모드",
  "분리 서비스 실행 모드",
  "Notification",
  "Reporting",
  "Payment",
  "Reservation",
  "Ticket",
  "Gateway",
  "docker compose config",
  "헬스체크"
)

Assert-TextContains "Makefile" @(
  "compose-config",
  "msa-local-check"
)

if ($ValidateConfig -or $RequireDocker -or $CheckRunning) {
  Assert-UserDirectoryToken $EnvFile
  Invoke-DockerComposeConfig $EnvFile
}
Invoke-DockerComposeRunningCheck $EnvFile

if ($Warnings.Count -gt 0) {
  Write-Host ""
  Write-Host "Warnings:" -ForegroundColor Yellow
  foreach ($warning in $Warnings) {
    Write-Host " - $warning" -ForegroundColor Yellow
  }
}

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA local compose readiness failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA local compose readiness passed." -ForegroundColor Green
Write-Host "Optional compose config: powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -ValidateConfig"
Write-Host "Optional running check: powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -CheckRunning"
