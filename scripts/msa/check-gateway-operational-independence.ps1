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

function Assert-RouteBlockContains {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string]$Route,
    [Parameter(Mandatory = $true)][string[]]$Terms
  )

  $resolved = Resolve-RepoPath $Path
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing text file: $Path"
    return
  }

  $content = Get-Content -Raw -Path $resolved
  $escapedRoute = [regex]::Escape($Route)
  $match = [regex]::Match($content, "location\s+(?:=\s+)?$escapedRoute\s*\{(?<body>.*?)\}", "Singleline")
  if (-not $match.Success) {
    Add-Failure "$Path must define route block '$Route'"
    return
  }

  $body = $match.Groups["body"].Value
  foreach ($term in $Terms) {
    if ($body -notmatch [regex]::Escape($term)) {
      Add-Failure "$Path route '$Route' must contain '$term'"
    }
  }
}

function Assert-ServiceBlockContains {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string]$Service,
    [Parameter(Mandatory = $true)][string[]]$Terms
  )

  $resolved = Resolve-RepoPath $Path
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing text file: $Path"
    return
  }

  $content = Get-Content -Raw -Path $resolved
  $escapedService = [regex]::Escape($Service)
  $match = [regex]::Match(
    $content,
    "(?ms)^\s{2}$escapedService\s*:\s*(?<body>.*?)(?=^\s{2}\S|\z)"
  )
  if (-not $match.Success) {
    Add-Failure "$Path must define service block '$Service'"
    return
  }

  $body = $match.Groups["body"].Value
  foreach ($term in $Terms) {
    if ($body -notmatch [regex]::Escape($term)) {
      Add-Failure "$Path service '$Service' must contain '$term'"
    }
  }
}

Write-Host "MSA gateway operational independence check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

foreach ($path in @("gateway/nginx.conf", "gateway/nginx.cutover.conf.template")) {
  Assert-TextContains $path @("resolver 127.0.0.11 valid=10s ipv6=off;")
  $content = Get-Content -Raw -Path (Resolve-RepoPath $path)
  foreach ($upstream in [regex]::Matches($content, 'upstream\s+\w+\s*\{(?<body>.*?)\}', 'Singleline')) {
    if ($upstream.Groups['body'].Value -notmatch 'zone\s+\w+\s+64k;' -or
        $upstream.Groups['body'].Value -notmatch 'server\s+[^;]+\s+resolve;') {
      Add-Failure "$path upstream must use a shared zone and dynamic DNS resolution"
    }
  }
}

# Location-level proxy headers suppress inherited server headers in Nginx.
$cutover = Get-Content -Raw -Path (Resolve-RepoPath "gateway/nginx.cutover.conf.template")
foreach ($location in [regex]::Matches($cutover, 'location\s+[^\{]+\{(?<body>.*?)\}', 'Singleline')) {
  $body = $location.Groups['body'].Value
  if ($body -match 'proxy_pass\s' -and
      ($body -notmatch 'proxy_set_header Host \$host;' -or
       $body -notmatch 'proxy_set_header X-Trace-Id \$ticketwar_trace_id;')) {
    Add-Failure "Cutover proxy locations must explicitly preserve Host and trace headers"
  }
}

Assert-PathExists "gateway/nginx.conf"
Assert-PathExists "gateway/nginx.public.conf"
Assert-PathExists "docker-compose.gateway-public.yml"
Assert-PathExists "docs/msa-gateway-operational-independence-v1.md"

Assert-TextContains "gateway/nginx.conf" @(
  "location = /internal",
  "location /internal/",
  "return 404",
  "proxy_set_header X-Trace-Id",
  "proxy_read_timeout 3600s"
)

Assert-RouteBlockContains "gateway/nginx.conf" "/internal" @("return 404")
Assert-RouteBlockContains "gateway/nginx.conf" "/internal/" @("return 404")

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
  "location /api/",
  "location /ws/",
  "frontend_upstream",
  "backend_upstream"
)

Assert-RouteBlockContains "gateway/nginx.public.conf" "/internal" @("return 404")
Assert-RouteBlockContains "gateway/nginx.public.conf" "/internal/" @("return 404")

Assert-TextNotContains "gateway/nginx.public.conf" @(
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

Assert-TextContains "docker-compose.gateway-public.yml" @(
  "public-gateway",
  "./gateway/nginx.public.conf:/etc/nginx/nginx.conf:ro",
  "ports: !reset []"
)

$internalServices = @(
  "notification-service",
  "reporting-service",
  "payment-service",
  "reservation-service",
  "ticket-service"
)
foreach ($service in $internalServices) {
  Assert-ServiceBlockContains "docker-compose.gateway-public.yml" $service @("ports: !reset []")
}

Assert-TextContains "docs/msa-gateway-operational-independence-v1.md" @(
  "local gateway profile",
  "public gateway profile",
  "Gateway route rollback",
  "Internal API exposure",
  "Service independent operation",
  "MSA v1 completion",
  "ports: !reset []"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA gateway operational independence check failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA gateway operational independence check passed." -ForegroundColor Green
