param(
  [string]$HostName = $(if ($env:DB_HOST) { $env:DB_HOST } else { "localhost" }),
  [int]$Port = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 5432 }),
  [string]$Database = $(if ($env:DB_NAME) { $env:DB_NAME } else { "ticket_war" }),
  [string]$Username = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "ticket_user" }),
  [string]$Password = $(if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "ticket_pass" }),
  [switch]$PreferDocker
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$SqlPath = Join-Path $ScriptDir "seed-local-simulation.sql"
$ComposeEnvPath = Join-Path $RepoRoot "compose.local.env"
if (-not (Test-Path $ComposeEnvPath)) {
  $ComposeEnvPath = Join-Path $RepoRoot "compose.local.env.example"
}

if (-not (Test-Path $SqlPath)) {
  throw "Seed SQL not found: $SqlPath"
}

function Invoke-WithPsql {
  $psql = Get-Command psql -ErrorAction SilentlyContinue
  if (-not $psql) {
    return $false
  }

  Write-Host "Running simulation seed with local psql..." -ForegroundColor Cyan
  $previousPassword = $env:PGPASSWORD
  try {
    $env:PGPASSWORD = $Password
    & $psql.Source -h $HostName -p $Port -U $Username -d $Database -v ON_ERROR_STOP=1 -f $SqlPath
    if ($LASTEXITCODE -ne 0) {
      throw "psql exited with code $LASTEXITCODE"
    }
  } finally {
    $env:PGPASSWORD = $previousPassword
  }
  return $true
}

function Invoke-WithDockerCompose {
  $docker = Get-Command docker -ErrorAction SilentlyContinue
  if (-not $docker) {
    throw "Neither psql nor docker was found. Install PostgreSQL client tools or start Docker Desktop."
  }

  Write-Host "Running simulation seed through docker compose postgres service..." -ForegroundColor Cyan
  if (-not (Test-Path $ComposeEnvPath)) {
    throw "compose.local.env or compose.local.env.example was not found."
  }
  Push-Location $RepoRoot
  try {
    Get-Content -Raw $SqlPath |
      & $docker.Source compose --env-file $ComposeEnvPath -f docker-compose.yml exec -T postgres psql -U $Username -d $Database -v ON_ERROR_STOP=1
    if ($LASTEXITCODE -ne 0) {
      throw "docker compose psql exited with code $LASTEXITCODE"
    }
  } finally {
    Pop-Location
  }
}

if ($PreferDocker) {
  Invoke-WithDockerCompose
} elseif (-not (Invoke-WithPsql)) {
  Invoke-WithDockerCompose
}

Write-Host ""
Write-Host "Simulation seed is ready." -ForegroundColor Green
Write-Host "Common password: password"
Write-Host "User account: sim-user@example.com"
Write-Host "Browser E2E account: sim-browser@example.com"
Write-Host "Gift recipient: sim-gift-recipient@example.com"
Write-Host "Resale user: sim-resale-user@example.com"
Write-Host "Admin accounts: sim-ops@example.com, sim-policy@example.com, sim-game@example.com, sim-seat@example.com, sim-payment@example.com, sim-box@example.com, sim-gate@example.com, sim-auditor@example.com, sim-super@example.com"
Write-Host "Next smoke check: .\scripts\ops-simulation\smoke-check.ps1"
