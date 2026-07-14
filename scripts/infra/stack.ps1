param(
  [Parameter(Position = 0)]
  [ValidateSet("config", "pull", "up", "check", "ps", "logs", "restart", "down")]
  [string]$Action = "up",

  [string]$EnvFile = "compose.ecr.env",
  [string]$Service,
  [int]$HealthTimeoutSeconds = 120,
  [switch]$RemoveVolumes,
  [switch]$NoFollow
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$ComposeFile = Join-Path $RepoRoot "docker-compose.yml"
$ResolvedEnvFile = if ([System.IO.Path]::IsPathRooted($EnvFile)) {
  $EnvFile
} else {
  Join-Path $RepoRoot $EnvFile
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  throw "Docker CLI를 찾을 수 없습니다. Docker Engine과 Docker Compose v2를 먼저 설치하세요."
}

if (-not (Test-Path $ResolvedEnvFile)) {
  throw "환경 파일을 찾을 수 없습니다: $ResolvedEnvFile`ncompose.ecr.env.example을 compose.ecr.env로 복사하고 이미지와 secret 값을 설정하세요."
}

$ComposeArgs = @(
  "compose",
  "--env-file", $ResolvedEnvFile,
  "-f", $ComposeFile
)

function Invoke-Compose {
  param([Parameter(Mandatory = $true)][string[]]$Arguments)

  & docker @ComposeArgs @Arguments
  if ($LASTEXITCODE -ne 0) {
    throw "docker compose $($Arguments -join ' ') 명령이 종료 코드 $LASTEXITCODE 로 실패했습니다."
  }
}

function Test-ComposeConfig {
  Invoke-Compose @("config", "--quiet")
  Write-Host "Compose 설정 검증 통과: docker-compose.yml + $EnvFile" -ForegroundColor Green
}

function Assert-InfraEnvReady {
  $envValues = @{}
  foreach ($line in Get-Content $ResolvedEnvFile) {
    if ($line -match '^\s*([^#][^=]*)=(.*)$') {
      $envValues[$Matches[1].Trim()] = $Matches[2].Trim()
    }
  }

  $imageKeys = @(
    "BACKEND_IMAGE",
    "FRONTEND_IMAGE",
    "NOTIFICATION_SERVICE_IMAGE",
    "REPORTING_SERVICE_IMAGE",
    "PAYMENT_SERVICE_IMAGE",
    "RESERVATION_SERVICE_IMAGE",
    "TICKET_SERVICE_IMAGE"
  )
  $secretKeys = @(
    "NOTIFICATION_INTERNAL_API_TOKEN",
    "REPORTING_INTERNAL_API_TOKEN",
    "PAYMENT_INTERNAL_API_TOKEN",
    "RESERVATION_INTERNAL_API_TOKEN",
    "TICKET_INTERNAL_API_TOKEN",
    "JWT_SECRET",
    "TRAFFIC_QUEUE_TOKEN_SECRET",
    "PAYMENT_WEBHOOK_SECRET",
    "PAYMENT_CHECKOUT_TOKEN_SECRET",
    "TICKET_QR_SECRET"
  )
  $failures = New-Object System.Collections.Generic.List[string]

  foreach ($key in $imageKeys) {
    $value = $envValues[$key]
    if ([string]::IsNullOrWhiteSpace($value)) {
      $failures.Add("$key 누락")
    } elseif ($value -match '123456789012|<.+>' -or $value -match ':latest$') {
      $failures.Add("$key 는 실제 registry 주소와 불변 태그(Git SHA 또는 버전)가 필요함")
    }
  }
  foreach ($key in $secretKeys) {
    $value = $envValues[$key]
    if ([string]::IsNullOrWhiteSpace($value) -or $value -match '^(change-this|change-me)') {
      $failures.Add("$key 는 안전한 테스트 환경 값이 필요함")
    }
  }

  if ($failures.Count -gt 0) {
    throw "인프라 실행 preflight 실패:`n - $($failures -join "`n - ")"
  }
  Write-Host "이미지 태그와 필수 secret preflight 통과" -ForegroundColor Green
}

function Get-ContainerState {
  param([Parameter(Mandatory = $true)][string]$TargetService)

  $containerId = (& docker @ComposeArgs ps -q $TargetService | Select-Object -First 1)
  if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($containerId)) {
    return "missing"
  }

  $state = & docker inspect --format "{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}" $containerId.Trim()
  if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($state)) {
    return "unknown"
  }
  return $state.Trim()
}

function Wait-ForStack {
  $services = @(& docker @ComposeArgs config --services)
  if ($LASTEXITCODE -ne 0 -or $services.Count -eq 0) {
    throw "Compose 서비스 목록을 확인할 수 없습니다."
  }

  $deadline = (Get-Date).AddSeconds($HealthTimeoutSeconds)
  do {
    $pending = New-Object System.Collections.Generic.List[string]
    $failed = New-Object System.Collections.Generic.List[string]

    foreach ($target in $services) {
      $state = Get-ContainerState $target
      switch ($state) {
        "healthy" { }
        "running" { }
        "starting" { $pending.Add("${target}:starting") }
        "created" { $pending.Add("${target}:created") }
        "restarting" { $pending.Add("${target}:restarting") }
        default { $failed.Add("${target}:$state") }
      }
    }

    if ($failed.Count -gt 0) {
      throw "실행되지 않거나 비정상인 서비스가 있습니다: $($failed -join ', ')"
    }
    if ($pending.Count -eq 0) {
      Write-Host "모든 Compose 서비스가 running/healthy 상태입니다." -ForegroundColor Green
      return
    }

    Write-Host "서비스 준비 대기: $($pending -join ', ')"
    Start-Sleep -Seconds 3
  } while ((Get-Date) -lt $deadline)

  throw "$HealthTimeoutSeconds 초 안에 모든 서비스가 준비되지 않았습니다."
}

Push-Location $RepoRoot
try {
  switch ($Action) {
    "config" {
      Test-ComposeConfig
    }
    "pull" {
      Test-ComposeConfig
      Assert-InfraEnvReady
      Invoke-Compose @("pull")
    }
    "up" {
      Test-ComposeConfig
      Assert-InfraEnvReady
      Invoke-Compose @("pull")
      Invoke-Compose @("up", "-d")
      Wait-ForStack
      Invoke-Compose @("ps")
    }
    "check" {
      Test-ComposeConfig
      Wait-ForStack
      Invoke-Compose @("ps")
    }
    "ps" {
      Invoke-Compose @("ps")
    }
    "logs" {
      $logArgs = @("logs", "--tail", "200")
      if (-not $NoFollow) {
        $logArgs += "--follow"
      }
      if (-not [string]::IsNullOrWhiteSpace($Service)) {
        $logArgs += $Service
      }
      Invoke-Compose $logArgs
    }
    "restart" {
      if ([string]::IsNullOrWhiteSpace($Service)) {
        throw "restart에는 -Service <service-name>이 필요합니다."
      }
      Invoke-Compose @("restart", $Service)
      Wait-ForStack
    }
    "down" {
      $downArgs = @("down")
      if ($RemoveVolumes) {
        $downArgs += "--volumes"
        Write-Warning "PostgreSQL과 Redis 로컬 볼륨을 함께 삭제합니다."
      }
      Invoke-Compose $downArgs
    }
  }
} finally {
  Pop-Location
}
