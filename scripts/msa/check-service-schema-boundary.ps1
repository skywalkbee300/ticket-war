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

Write-Host "MSA service schema boundary contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "docs/msa-db-ownership-map-v1.json"
Assert-PathExists "docs/msa-db-ownership-split-v1.md"
Assert-PathExists "scripts/msa-db/prepare-service-schemas.sql"

$contractPath = Resolve-RepoPath "docs/msa-db-ownership-map-v1.json"
if (Test-Path $contractPath) {
  $contract = Get-Content -Raw -Path $contractPath | ConvertFrom-Json
  $services = $contract.services.PSObject.Properties
  $schemaMap = $contract.schemaSeparatedMode.schemas
} else {
  $services = @()
  $schemaMap = $null
}

foreach ($serviceEntry in $services) {
  $serviceName = $serviceEntry.Name
  $schema = [string]$serviceEntry.Value.schema
  $schemaMapEntry = $null
  if ($null -ne $schemaMap) {
    $schemaMapEntry = $schemaMap.PSObject.Properties | Where-Object { $_.Name -eq $serviceName } | Select-Object -First 1
  }
  if ($null -eq $schemaMapEntry) {
    Add-Failure "docs/msa-db-ownership-map-v1.json schemaSeparatedMode.schemas must define $serviceName"
  } elseif ([string]$schemaMapEntry.Value -ne $schema) {
    Add-Failure "$serviceName schema mismatch: service schema '$schema' != schemaSeparatedMode '$($schemaMapEntry.Value)'"
  }

  $envPrefix = ($serviceName -replace "-service", "").ToUpperInvariant()
  $schemaEnv = "${envPrefix}_DB_SCHEMA"
  $usernameEnv = "${envPrefix}_DB_USERNAME"
  $passwordEnv = "${envPrefix}_DB_PASSWORD"
  $applicationPath = "$serviceName/src/main/resources/application.yml"

  Assert-TextContains $applicationPath @(
    "currentSchema=`${$schemaEnv",
    $usernameEnv,
    $passwordEnv
  )

  Assert-TextContains "docker-compose.yml" @(
    "$schemaEnv`: `${$schemaEnv`:-public}",
    "$usernameEnv`: `${$usernameEnv`:-ticket_user}",
    "$passwordEnv`: `${$passwordEnv`:-ticket_pass}"
  )

  Assert-TextContains "compose.local.env.example" @(
    "$schemaEnv=public",
    "$usernameEnv=ticket_user",
    "$passwordEnv=ticket_pass"
  )

  Assert-TextContains "scripts/msa-db/prepare-service-schemas.sql" @($schema)
}

Assert-TextContains "docs/msa-db-ownership-split-v1.md" @(
  "schema-separated mode",
  "service별 Flyway",
  "DB user",
  "read-only",
  "direct JOIN",
  "backfill",
  "rollback"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA service schema boundary contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
$serviceCount = @($services).Count
Write-Host "MSA service schema boundary contract passed: $serviceCount services" -ForegroundColor Green
