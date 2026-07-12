param(
  [string]$SourceContainer = "ticket-war-postgres",
  [string]$SourceDatabase = $(if ($env:DB_NAME) { $env:DB_NAME } else { "ticket_war" }),
  [string]$SourceUsername = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "ticket_user" }),
  [switch]$AllowDataMutation
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$FixturePath = Join-Path $PSScriptRoot "seed-populated-cutover-fixture.sql"

if (-not (Test-Path $FixturePath)) {
  throw "Missing populated cutover fixture: $FixturePath"
}

if (-not $AllowDataMutation) {
  throw "This rehearsal inserts fixture data. Re-run with -AllowDataMutation against a disposable or approved snapshot."
}

$running = & docker inspect --format "{{.State.Running}}" $SourceContainer 2>$null
if ($LASTEXITCODE -ne 0 -or $running -ne "true") {
  throw "Container '$SourceContainer' is not running. Start the local compose stack first."
}

Write-Host "Seeding populated MSA cutover fixture ..." -ForegroundColor Cyan
Get-Content -Raw $FixturePath |
  & docker exec -i $SourceContainer psql -v ON_ERROR_STOP=1 -U $SourceUsername -d $SourceDatabase
if ($LASTEXITCODE -ne 0) {
  throw "Populated MSA cutover fixture failed."
}

Write-Host "Populated MSA cutover fixture is ready." -ForegroundColor Green
