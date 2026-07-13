param(
  [switch]$AllowDataDestruction
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")

if (-not $AllowDataDestruction) {
  throw "Resetting isolated databases deletes local service-owned data. Re-run with -AllowDataDestruction after confirming the shared DB must remain untouched."
}

$composeArgs = @(
  "compose",
  "--env-file", "compose.local.env",
  "-f", "docker-compose.yml",
  "-f", "docker-compose.local.yml",
  "-f", "docker-compose.msa-isolated.yml"
)

$services = @(
  "payment-service",
  "reservation-service",
  "ticket-service",
  "notification-service",
  "reporting-service",
  "payment-db",
  "reservation-db",
  "ticket-db",
  "notification-db",
  "reporting-db"
)

$volumes = @(
  "ticket-war_payment-db-data",
  "ticket-war_reservation-db-data",
  "ticket-war_ticket-db-data",
  "ticket-war_notification-db-data",
  "ticket-war_reporting-db-data"
)

Push-Location $RepoRoot
try {
  Write-Host "Stopping isolated services and databases ..." -ForegroundColor Cyan
  & docker @composeArgs stop @services
  if ($LASTEXITCODE -ne 0) {
    throw "Failed to stop isolated services."
  }

  Write-Host "Removing isolated service containers ..." -ForegroundColor Cyan
  & docker @composeArgs rm -sf @services
  if ($LASTEXITCODE -ne 0) {
    throw "Failed to remove isolated service containers."
  }

  foreach ($volume in $volumes) {
    $exists = & docker volume inspect $volume 2>$null
    if ($LASTEXITCODE -eq 0) {
      Write-Host "Removing $volume ..." -ForegroundColor Yellow
      & docker volume rm $volume | Out-Null
      if ($LASTEXITCODE -ne 0) {
        throw "Failed to remove isolated volume '$volume'."
      }
    }
  }

  Write-Host "Recreating isolated databases and services ..." -ForegroundColor Cyan
  & docker @composeArgs up -d --build @services
  if ($LASTEXITCODE -ne 0) {
    throw "Failed to recreate isolated services."
  }
} finally {
  Pop-Location
}

Write-Host "Isolated service databases were recreated. Shared postgres, redis, kafka, backend, frontend, and gateway data were not removed." -ForegroundColor Green
