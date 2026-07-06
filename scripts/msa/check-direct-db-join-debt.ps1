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

function Convert-ToStringArray {
  param($Value)

  if ($null -eq $Value) {
    return @()
  }
  if ($Value -is [array]) {
    return @($Value | ForEach-Object { [string]$_ })
  }
  return @([string]$Value)
}

function Get-ServiceSourceText {
  param([Parameter(Mandatory = $true)][string]$ServiceName)

  $sourceRoot = Resolve-RepoPath "$ServiceName/src/main/java"
  if (-not (Test-Path $sourceRoot)) {
    Add-Failure "Missing source root: $ServiceName/src/main/java"
    return ""
  }

  return (Get-ChildItem -Path $sourceRoot -Recurse -Filter "*.java" |
      ForEach-Object { Get-Content -Raw -Path $_.FullName }) -join "`n"
}

function Get-TableSqlPattern {
  param([Parameter(Mandatory = $true)][string]$TableName)

  $escaped = [regex]::Escape($TableName)
  return '(?<![A-Za-z0-9_])(?:"?[A-Za-z_][A-Za-z0-9_]*"?\.)?"?' + $escaped + '"?(?![A-Za-z0-9_])'
}

function Test-JoinReference {
  param(
    [Parameter(Mandatory = $true)][string]$Content,
    [Parameter(Mandatory = $true)][string]$TableName
  )

  $tablePattern = Get-TableSqlPattern $TableName
  return $Content -match "(?is)\bJOIN\s+$tablePattern"
}

Write-Host "MSA direct DB JOIN debt check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

$contractPath = Resolve-RepoPath "docs/msa-db-ownership-map-v1.json"
$planPath = Resolve-RepoPath "docs/msa-direct-db-join-removal-plan-v1.md"

if (-not (Test-Path $contractPath)) {
  Add-Failure "Missing DB ownership map: docs/msa-db-ownership-map-v1.json"
}
if (-not (Test-Path $planPath)) {
  Add-Failure "Missing direct JOIN removal plan: docs/msa-direct-db-join-removal-plan-v1.md"
}

if ($Failures.Count -eq 0) {
  $contract = Get-Content -Raw -Path $contractPath | ConvertFrom-Json
  $plan = Get-Content -Raw -Path $planPath
  foreach ($entry in $contract.services.PSObject.Properties) {
    $serviceName = $entry.Name
    $definition = $entry.Value
    $ownedTables = Convert-ToStringArray $definition.ownedTables
    $readTables = Convert-ToStringArray $definition.readTables
    $removalTargets = Convert-ToStringArray $definition.directJoinRemovalTarget
    $allowedReportingJoins = @()

    if ($serviceName -eq "reporting-service") {
      $allowedReportingJoins = $readTables
    }

    $content = Get-ServiceSourceText $serviceName
    foreach ($table in $readTables) {
      if (-not (Test-JoinReference $content $table)) {
        continue
      }

      $isOwned = $ownedTables -contains $table
      $isTrackedRemoval = $removalTargets -contains $table
      $isReportingProjection = $allowedReportingJoins -contains $table

      if (-not $isOwned -and -not $isTrackedRemoval -and -not $isReportingProjection) {
        Add-Failure "$serviceName directly JOINs read table '$table' without directJoinRemovalTarget"
      }
      $trackingKey = "${serviceName}:$table"
      if ($isTrackedRemoval -and ($plan -notmatch [regex]::Escape($trackingKey))) {
        Add-Failure "docs/msa-direct-db-join-removal-plan-v1.md must document $trackingKey"
      }
    }
  }
}

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA direct DB JOIN debt check failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA direct DB JOIN debt check passed." -ForegroundColor Green
