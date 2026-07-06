param(
  [switch]$RunGradle
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$Failures = New-Object System.Collections.Generic.List[string]

function Resolve-RepoPath {
  param([Parameter(Mandatory = $true)][string]$Path)
  return Join-Path $RepoRoot $Path
}

function Add-Failure {
  param([Parameter(Mandatory = $true)][string]$Message)
  $Failures.Add($Message)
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

function Invoke-NativeCommand {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][scriptblock]$Command
  )

  & $Command
  if ($LASTEXITCODE -ne 0) {
    throw "$Name failed with exit code $LASTEXITCODE"
  }
}

$services = @(
  @{
    Name = "notification-service"
    Port = "18081"
    InternalPrefix = "/internal/notifications"
    TokenEnv = "NOTIFICATION_INTERNAL_API_TOKEN"
  },
  @{
    Name = "reporting-service"
    Port = "18082"
    InternalPrefix = "/internal/reports"
    TokenEnv = "REPORTING_INTERNAL_API_TOKEN"
  },
  @{
    Name = "payment-service"
    Port = "18083"
    InternalPrefix = "/internal/payments"
    TokenEnv = "PAYMENT_INTERNAL_API_TOKEN"
  },
  @{
    Name = "reservation-service"
    Port = "18084"
    InternalPrefix = "/internal/reservations"
    TokenEnv = "RESERVATION_INTERNAL_API_TOKEN"
  },
  @{
    Name = "ticket-service"
    Port = "18085"
    InternalPrefix = "/internal/tickets"
    TokenEnv = "TICKET_INTERNAL_API_TOKEN"
  }
)

Write-Host "MSA service quality contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

foreach ($service in $services) {
  $name = $service.Name
  $port = $service.Port
  $internalPrefix = $service.InternalPrefix
  $tokenEnv = $service.TokenEnv

  Assert-PathExists "$name/build.gradle"
  Assert-PathExists "$name/settings.gradle"
  Assert-PathExists "$name/Dockerfile"
  Assert-PathExists "$name/src/main/resources/application.yml"
  Assert-PathExists "$name/src/main/java"
  Assert-PathExists "$name/src/test/java"

  Assert-TextContains "$name/build.gradle" @(
    "org.springframework.boot",
    "com.diffplug.spotless",
    "useJUnitPlatform"
  )

  Assert-TextContains "$name/Dockerfile" @(
    "EXPOSE $port",
    "bootJar"
  )

  Assert-TextContains "$name/src/main/resources/application.yml" @(
    "port: `${",
    $tokenEnv,
    "jdbc:postgresql",
    "management:"
  )

  $javaFiles = Get-ChildItem -Path (Resolve-RepoPath "$name/src/main/java") -Recurse -Filter "*.java"
  $joinedJava = ($javaFiles | ForEach-Object { Get-Content -Raw -Path $_.FullName }) -join "`n"
  if ($joinedJava -notmatch [regex]::Escape("/api/v1/health")) {
    Add-Failure "$name must expose /api/v1/health"
  }
  if ($joinedJava -notmatch [regex]::Escape($internalPrefix)) {
    Add-Failure "$name must expose internal prefix $internalPrefix"
  }
  if ($joinedJava -notmatch [regex]::Escape("InternalApiTokenFilter")) {
    Add-Failure "$name must protect /internal/** with InternalApiTokenFilter"
  }

  $testFiles = Get-ChildItem -Path (Resolve-RepoPath "$name/src/test/java") -Recurse -Filter "*.java"
  if (-not $testFiles) {
    Add-Failure "$name must contain at least one test class"
  }
}

Assert-PathExists "gateway/nginx.conf"
Assert-TextContains "gateway/nginx.conf" @(
  "listen 8080",
  "frontend_upstream",
  "backend_upstream",
  "notification_upstream",
  "reporting_upstream",
  "payment_upstream",
  "reservation_upstream",
  "ticket_upstream",
  "/api/",
  "/ws/",
  "proxy_read_timeout 3600s",
  "proxy_send_timeout 3600s",
  "proxy_buffering off",
  "/internal/notifications/",
  "/internal/reports/",
  "/internal/payments/",
  "/internal/reservations/",
  "/internal/tickets/"
)

Assert-TextContains "docker-compose.yml" @(
  "ticket-war-gateway",
  "local-gateway",
  "nginx:1.27-alpine",
  "GATEWAY_BIND_ADDRESS",
  "GATEWAY_PORT",
  "./gateway/nginx.conf:/etc/nginx/nginx.conf:ro"
)

Assert-TextContains ".github/workflows/ci.yml" @(
  "MSA Service Quality",
  "matrix:",
  "notification-service",
  "reporting-service",
  "payment-service",
  "reservation-service",
  "ticket-service"
)

if ($RunGradle) {
  $gradleWrapper = Resolve-RepoPath "backend/gradlew"
  if ($env:OS -eq "Windows_NT" -or $IsWindows) {
    $gradleWrapper = Resolve-RepoPath "backend/gradlew.bat"
  }

  foreach ($service in $services) {
    Push-Location $RepoRoot
    try {
      Invoke-NativeCommand "$($service.Name) Gradle quality gate" {
        & $gradleWrapper -p $service.Name spotlessCheck test --no-daemon
      }
    } finally {
      Pop-Location
    }
  }
}

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA service quality contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA service quality contract passed: $($services.Count) services" -ForegroundColor Green
