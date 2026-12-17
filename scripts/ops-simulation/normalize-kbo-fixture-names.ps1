$ErrorActionPreference = "Stop"
$sql = Get-Content -Raw -Encoding UTF8 (Join-Path $PSScriptRoot "normalize-kbo-fixture-names.sql")

# Only existing local fixture labels are updated; do not reseed or backfill transactions.
foreach ($container in @("ticket-war-postgres", "ticket-war-ticket-db", "ticket-war-reporting-db")) {
  $sql | docker exec -i $container sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
  if ($LASTEXITCODE -ne 0) { throw "Fixture name update failed in $container" }
}

docker exec ticket-war-redis redis-cli DEL 'gameList::SimpleKey []'
if ($LASTEXITCODE -ne 0) { throw "Failed to evict the game-list cache" }
Write-Host "KBO fixture names updated. No game or booking rows were deleted."
