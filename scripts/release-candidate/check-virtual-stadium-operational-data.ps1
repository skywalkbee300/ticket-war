param(
  [string]$EnvFile = $(if (Test-Path "compose.local.env") { "compose.local.env" } else { "compose.local.env.example" }),
  [string]$ComposeProject = "ticket-war"
)

$ErrorActionPreference = "Stop"
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$SqlPath = Join-Path $ScriptDir "virtual-stadium-operational-data.sql"

if (-not (Test-Path $SqlPath)) {
  throw "Virtual stadium operational SQL not found: $SqlPath"
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  throw "Docker CLI is required for the database-backed stadium validation"
}

Push-Location $RepoRoot
try {
  $env:PGCLIENTENCODING = "UTF8"
  $containerId = docker compose --env-file $EnvFile -p $ComposeProject -f docker-compose.yml ps -q postgres
  if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($containerId)) {
    throw "The postgres compose service is not running"
  }

  Get-Content -Raw -Path $SqlPath |
    docker compose --env-file $EnvFile -p $ComposeProject -f docker-compose.yml exec -T postgres `
      psql -v ON_ERROR_STOP=1 -U ticket_user -d ticket_war
  if ($LASTEXITCODE -ne 0) {
    throw "Virtual stadium operational data validation failed"
  }
} finally {
  Pop-Location
}

Write-Host "Virtual stadium operational data validation passed." -ForegroundColor Green
