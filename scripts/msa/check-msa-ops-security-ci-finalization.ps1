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

function Assert-TextNotContains {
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
    if ($content -match [regex]::Escape($term)) {
      Add-Failure "$Path must not contain '$term'"
    }
  }
}

function Assert-OrderedTextContains {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string]$StartTerm,
    [Parameter(Mandatory = $true)][string]$EndTerm,
    [Parameter(Mandatory = $true)][string[]]$Terms
  )

  $resolved = Resolve-RepoPath $Path
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing text file: $Path"
    return
  }

  $content = Get-Content -Raw -Path $resolved
  $start = $content.IndexOf($StartTerm, [System.StringComparison]::Ordinal)
  if ($start -lt 0) {
    Add-Failure "$Path must contain block start '$StartTerm'"
    return
  }
  $end = $content.IndexOf($EndTerm, $start + $StartTerm.Length, [System.StringComparison]::Ordinal)
  if ($end -lt 0) {
    Add-Failure "$Path must contain block end '$EndTerm' after '$StartTerm'"
    return
  }

  $block = $content.Substring($start, $end - $start)
  foreach ($term in $Terms) {
    if ($block -notmatch [regex]::Escape($term)) {
      Add-Failure "$Path block '$StartTerm' must contain '$term'"
    }
  }
}

function Assert-ServiceContracts {
  param(
    [Parameter(Mandatory = $true)][object[]]$Services
  )

  foreach ($service in $Services) {
    $name = $service.Name
    Assert-PathExists "$name/Dockerfile"
    Assert-TextContains "$name/src/main/resources/application.yml" @(
      $service.TokenEnv,
      $service.TokenHeaderEnv,
      "management:",
      "server:"
    )
    if ($service.GatewayDirect) {
      Assert-TextContains "gateway/nginx.cutover.conf.template" @($service.Upstream)
    }
    Assert-TextContains "docker-compose.yml" @(
      $name,
      $service.TokenEnv,
      $service.TokenHeaderEnv,
      "com.ticketwar.msa-ready",
      "condition: service_healthy"
    )
    Assert-TextContains "compose.local.env.example" @(
      $service.BaseUrlEnv,
      $service.TokenEnv,
      $service.TokenHeaderEnv
    )
    Assert-TextContains "backend/.env.example" @(
      $service.BaseUrlEnv,
      $service.TokenEnv,
      $service.TokenHeaderEnv
    )
  }
}

$internalTokenFilters = @(
  "notification-service/src/main/java/com/ticketwar/notificationservice/config/InternalApiTokenFilter.java",
  "reporting-service/src/main/java/com/ticketwar/reportingservice/config/InternalApiTokenFilter.java",
  "payment-service/src/main/java/com/ticketwar/paymentservice/config/InternalApiTokenFilter.java",
  "reservation-service/src/main/java/com/ticketwar/reservationservice/config/InternalApiTokenFilter.java",
  "ticket-service/src/main/java/com/ticketwar/ticketservice/config/InternalApiTokenFilter.java"
)

$services = @(
  @{
    Name = "notification-service"
    Upstream = "notification_upstream"
    GatewayDirect = $false
    InternalRoute = "/internal/notifications/"
    BaseUrlEnv = "NOTIFICATION_SERVICE_BASE_URL"
    TokenEnv = "NOTIFICATION_INTERNAL_API_TOKEN"
    TokenHeaderEnv = "NOTIFICATION_INTERNAL_API_TOKEN_HEADER"
  },
  @{
    Name = "reporting-service"
    Upstream = "reporting_upstream"
    GatewayDirect = $true
    InternalRoute = "/internal/reports/"
    BaseUrlEnv = "REPORTING_SERVICE_BASE_URL"
    TokenEnv = "REPORTING_INTERNAL_API_TOKEN"
    TokenHeaderEnv = "REPORTING_INTERNAL_API_TOKEN_HEADER"
  },
  @{
    Name = "payment-service"
    Upstream = "payment_upstream"
    GatewayDirect = $true
    InternalRoute = "/internal/payments/"
    BaseUrlEnv = "PAYMENT_SERVICE_BASE_URL"
    TokenEnv = "PAYMENT_INTERNAL_API_TOKEN"
    TokenHeaderEnv = "PAYMENT_INTERNAL_API_TOKEN_HEADER"
  },
  @{
    Name = "reservation-service"
    Upstream = "reservation_upstream"
    GatewayDirect = $true
    InternalRoute = "/internal/reservations/"
    BaseUrlEnv = "RESERVATION_SERVICE_BASE_URL"
    TokenEnv = "RESERVATION_INTERNAL_API_TOKEN"
    TokenHeaderEnv = "RESERVATION_INTERNAL_API_TOKEN_HEADER"
  },
  @{
    Name = "ticket-service"
    Upstream = "ticket_upstream"
    GatewayDirect = $true
    InternalRoute = "/internal/tickets/"
    BaseUrlEnv = "TICKET_SERVICE_BASE_URL"
    TokenEnv = "TICKET_INTERNAL_API_TOKEN"
    TokenHeaderEnv = "TICKET_INTERNAL_API_TOKEN_HEADER"
  }
)

Write-Host "MSA ops/security/CI finalization contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "docs/msa-ops-security-ci-finalization-v1.md"
Assert-PathExists "docs/msa-gateway-operational-independence-v1.md"
Assert-PathExists "gateway/nginx.public.conf"
Assert-PathExists "docker-compose.gateway-public.yml"
Assert-PathExists "scripts/msa/check-gateway-operational-independence.ps1"
Assert-TextContains "docs/msa-ops-security-ci-finalization-v1.md" @(
  "Gateway/Internal Route Policy",
  "Internal API Token Policy",
  "모든 internal service",
  "Docker Compose Contract",
  "CI/Preflight Contract",
  "Rollback and Failure Policy",
  "MSA v2 Follow-up",
  "/internal/**",
  "X-Internal-Service-Token",
  "모든 실행 모드에서 token 누락과 빈 값을 허용하지 않는다",
  "token 미설정은 503",
  "GATEWAY_BIND_ADDRESS=127.0.0.1",
  "MSA_SERVICE_BIND_ADDRESS=127.0.0.1",
  "service_healthy",
  "Release Candidate Readiness Check",
  "gateway/nginx.public.conf",
  "docker-compose.gateway-public.yml",
  "check-gateway-operational-independence.ps1",
  "ports: !reset []"
)

Assert-TextContains "docs/msa-gateway-operational-independence-v1.md" @(
  "local gateway profile",
  "public gateway profile",
  "Gateway route rollback",
  "Internal API exposure",
  "Service independent operation",
  "MSA v1 completion",
  "ports: !reset []"
)

Assert-TextContains "gateway/nginx.conf" @(
  "listen 8080",
  "frontend_upstream",
  "backend_upstream",
  "map `$http_x_trace_id `$ticketwar_trace_id",
  "`$request_id",
  "proxy_set_header X-Trace-Id",
  "`$ticketwar_trace_id",
  "/api/",
  "/ws/",
  "location = /internal",
  "location /internal/",
  "return 404"
)

Assert-TextNotContains "gateway/nginx.conf" @(
  "notification_upstream",
  "reporting_upstream",
  "payment_upstream",
  "reservation_upstream",
  "ticket_upstream",
  "proxy_pass http://notification_upstream",
  "proxy_pass http://reporting_upstream",
  "proxy_pass http://payment_upstream",
  "proxy_pass http://reservation_upstream",
  "proxy_pass http://ticket_upstream"
)

Assert-TextContains "gateway/nginx.public.conf" @(
  "location = /internal",
  "location /internal/",
  "return 404",
  "proxy_set_header X-Trace-Id",
  "/api/",
  "/ws/"
)

Assert-TextContains "docker-compose.gateway-public.yml" @(
  "public-gateway",
  "./gateway/nginx.public.conf:/etc/nginx/nginx.conf:ro",
  "ports: !reset []"
)

Assert-OrderedTextContains "gateway/nginx.conf" "location /ws/" "proxy_pass http://backend_upstream;" @(
  "proxy_http_version 1.1",
  "proxy_set_header Host",
  "proxy_set_header X-Real-IP",
  "proxy_set_header X-Forwarded-For",
  "proxy_set_header X-Forwarded-Proto",
  "proxy_set_header X-Forwarded-Host",
  "proxy_set_header X-Trace-Id",
  "proxy_set_header Upgrade",
  "proxy_set_header Connection"
)

Assert-TextContains "docker-compose.yml" @(
  "gateway:",
  "GATEWAY_BIND_ADDRESS:-127.0.0.1",
  "GATEWAY_PORT",
  "healthcheck:",
  "condition: service_healthy",
  "com.ticketwar.msa-ready",
  "INTERNAL_SERVICE_CONNECT_TIMEOUT",
  "INTERNAL_SERVICE_READ_TIMEOUT"
)

Assert-TextContains "compose.local.env.example" @(
  "GATEWAY_BIND_ADDRESS=127.0.0.1",
  "GATEWAY_PORT=",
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

Assert-TextContains ".github/workflows/ci.yml" @(
  "MSA Service Quality",
  "MSA Docker Build",
  "Check MSA operational readiness contract",
  "Check MSA ops/security/CI finalization contract",
  "Check MSA gateway operational independence contract",
  "Release Candidate Readiness Check"
)

Assert-TextContains "scripts/release-candidate/check-release-candidate.ps1" @(
  "docs/msa-ops-security-ci-finalization-v1.md",
  "docs/msa-gateway-operational-independence-v1.md",
  "scripts/msa/check-msa-ops-security-ci-finalization.ps1",
  "scripts/msa/check-gateway-operational-independence.ps1",
  "MSA ops/security/CI finalization contract",
  "MSA gateway operational independence contract"
)

Assert-ServiceContracts $services

foreach ($filter in $internalTokenFilters) {
  Assert-TextContains $filter @(
    "SERVICE_UNAVAILABLE",
    "Internal service token is not configured."
  )
}

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA ops/security/CI finalization contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA ops/security/CI finalization contract passed: $($services.Count) services" -ForegroundColor Green
