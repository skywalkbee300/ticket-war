param()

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

Write-Host "MSA operational readiness contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "docs/msa-operational-readiness-v2.md"
Assert-TextContains "docs/msa-operational-readiness-v2.md" @(
  "local mode",
  "msa-dev mode",
  "production-like mode",
  "/internal/**",
  "X-Trace-Id",
  "token이 설정된 모든 internal service",
  "token을 비워둘 수 있다",
  "msa-dev mode와 production-like mode에서는 token 누락",
  "timeout",
  "retry",
  "fallback",
  "structured log",
  "Docker image build",
  "changed path",
  "rollback",
  "shared DB"
)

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
  "/internal/notifications/",
  "/internal/reports/",
  "/internal/payments/",
  "/internal/reservations/",
  "/internal/tickets/"
)

Assert-TextContains "docker-compose.yml" @(
  "GATEWAY_BIND_ADDRESS:-127.0.0.1",
  "GATEWAY_PORT",
  "INTERNAL_SERVICE_CONNECT_TIMEOUT",
  "INTERNAL_SERVICE_READ_TIMEOUT",
  "condition: service_healthy",
  "com.ticketwar.boundary",
  "com.ticketwar.msa-ready"
)

Assert-TextContains "compose.local.env.example" @(
  "GATEWAY_BIND_ADDRESS=127.0.0.1",
  "INTERNAL_SERVICE_CONNECT_TIMEOUT=2s",
  "INTERNAL_SERVICE_READ_TIMEOUT=5s"
)

Assert-TextContains "backend/.env.example" @(
  "MSA_PAYMENT_ENABLED=false",
  "MSA_RESERVATION_ENABLED=false",
  "MSA_TICKET_ENABLED=false",
  "INTERNAL_SERVICE_CONNECT_TIMEOUT=2s",
  "INTERNAL_SERVICE_READ_TIMEOUT=5s"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/global/config/HttpClientConfig.java" @(
  "SimpleClientHttpRequestFactory",
  "setConnectTimeout",
  "setReadTimeout",
  "RestClient.Builder"
)

foreach ($clientPath in @(
    "backend/src/main/java/com/ticketwar/backend/integration/paymentservice/ExternalPaymentServiceClient.java",
    "backend/src/main/java/com/ticketwar/backend/integration/reservationservice/ExternalReservationServiceClient.java",
    "backend/src/main/java/com/ticketwar/backend/integration/ticketservice/ExternalTicketServiceClient.java"
  )) {
  Assert-TextContains $clientPath @(
    "MDC.get",
    "X-Trace-Id",
    "internalApiToken"
  )
}

foreach ($service in $services) {
  $name = $service.Name
  Assert-PathExists "$name/Dockerfile"
  Assert-TextContains "$name/Dockerfile" @("EXPOSE $($service.Port)")
  Assert-TextContains "$name/src/main/resources/application.yml" @(
    $service.TokenEnv,
    "management:",
    "server:"
  )
}

Assert-TextContains ".github/workflows/ci.yml" @(
  "MSA Service Quality",
  "MSA Docker Build",
  "docker build -f `${{ matrix.service }}/Dockerfile",
  "matrix:",
  "notification-service",
  "reporting-service",
  "payment-service",
  "reservation-service",
  "ticket-service",
  "Release Candidate Readiness Check"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA operational readiness contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA operational readiness contract passed: $($services.Count) services" -ForegroundColor Green
