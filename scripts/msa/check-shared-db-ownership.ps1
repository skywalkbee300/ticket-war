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

function Test-TableReference {
  param(
    [Parameter(Mandatory = $true)][string]$Content,
    [Parameter(Mandatory = $true)][string]$TableName
  )

  $tablePattern = Get-TableSqlPattern $TableName
  $entityPattern = '(?is)@Table\s*\(\s*name\s*=\s*"' + [regex]::Escape($TableName) + '"'
  return $Content -match "(?is)\bFROM\s+$tablePattern" `
      -or $Content -match "(?is)\bJOIN\s+$tablePattern" `
      -or $Content -match "(?is)\bINSERT\s+INTO\s+$tablePattern" `
      -or $Content -match "(?is)\bUPDATE\s+$tablePattern" `
      -or $Content -match "(?is)\bDELETE\s+FROM\s+$tablePattern" `
      -or $Content -match $entityPattern
}

function Test-TableWriteReference {
  param(
    [Parameter(Mandatory = $true)][string]$Content,
    [Parameter(Mandatory = $true)][string]$TableName
  )

  $tablePattern = Get-TableSqlPattern $TableName
  return $Content -match "(?is)\bINSERT\s+INTO\s+$tablePattern" `
      -or $Content -match "(?is)\bUPDATE\s+$tablePattern" `
      -or $Content -match "(?is)\bDELETE\s+FROM\s+$tablePattern"
}

Write-Host "Shared DB ownership contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-TextContains "docs/msa-db-ownership-v1.md" @(
  "Shared DB",
  "domain_event_consumer_inbox",
  "notification-service",
  "reporting-service",
  "payment-service",
  "reservation-service",
  "ticket-service",
  "소유 테이블",
  "허용 참조",
  "쓰기 허용",
  "차단 기준"
)

Assert-TextContains "docs/msa-db-ownership-map-v1.json" @(
  "schemaSeparatedMode",
  "payment_schema",
  "reservation_schema",
  "ticket_schema",
  "notification_schema",
  "reporting_schema",
  "ownedTables",
  "readTables",
  "writeTables",
  "directJoinRemovalTarget"
)

$contractPath = Resolve-RepoPath "docs/msa-db-ownership-map-v1.json"
if (-not (Test-Path $contractPath)) {
  Add-Failure "Missing DB ownership map: docs/msa-db-ownership-map-v1.json"
} else {
  $contract = Get-Content -Raw -Path $contractPath | ConvertFrom-Json
}

$knownTables = @()
$serviceAllowList = @{}
$serviceWriteAllowList = @{}

if ($null -ne $contract) {
  $knownTables = Convert-ToStringArray $contract.knownTables
  foreach ($entry in $contract.services.PSObject.Properties) {
    $serviceName = $entry.Name
    $definition = $entry.Value
    $ownedTables = Convert-ToStringArray $definition.ownedTables
    $readTables = Convert-ToStringArray $definition.readTables
    $writeTables = Convert-ToStringArray $definition.writeTables
    $transitionalWriteTables = Convert-ToStringArray $definition.transitionalWriteTables
    $schema = [string]$definition.schema

    if ([string]::IsNullOrWhiteSpace($schema)) {
      Add-Failure "$serviceName must declare a target schema in docs/msa-db-ownership-map-v1.json"
    }

    foreach ($declaredTable in @($ownedTables + $readTables + $writeTables + $transitionalWriteTables)) {
      if ($knownTables -notcontains $declaredTable) {
        Add-Failure "$serviceName declares unknown table '$declaredTable'"
      }
    }

    foreach ($writeTable in $writeTables) {
      if (($ownedTables -notcontains $writeTable) -and ($transitionalWriteTables -notcontains $writeTable)) {
        Add-Failure "$serviceName writes '$writeTable' but it is neither owned nor transitional"
      }
    }

    $serviceAllowList[$serviceName] = @($ownedTables + $readTables | Sort-Object -Unique)
    $serviceWriteAllowList[$serviceName] = @($writeTables | Sort-Object -Unique)
  }

  $ownedTableRegistry = @{}
  foreach ($entry in $contract.services.PSObject.Properties) {
    $serviceName = $entry.Name
    foreach ($ownedTable in (Convert-ToStringArray $entry.Value.ownedTables)) {
      if ($ownedTableRegistry.ContainsKey($ownedTable)) {
        Add-Failure "Table '$ownedTable' is owned by both $($ownedTableRegistry[$ownedTable]) and $serviceName"
      } else {
        $ownedTableRegistry[$ownedTable] = $serviceName
      }
    }
  }
}

foreach ($entry in $serviceAllowList.GetEnumerator()) {
  $serviceName = $entry.Key
  $allowedTables = $entry.Value
  $content = Get-ServiceSourceText $serviceName
  if ([string]::IsNullOrWhiteSpace($content)) {
    continue
  }

  if ($content -match "com\.ticketwar\.backend") {
    Add-Failure "$serviceName must not import backend monolith packages directly"
  }

  foreach ($table in $knownTables) {
    if ((Test-TableReference $content $table) -and ($allowedTables -notcontains $table)) {
      Add-Failure "$serviceName references table '$table' outside its shared DB ownership allowlist"
    }
  }

  $writeAllowedTables = $serviceWriteAllowList[$serviceName]
  foreach ($table in $knownTables) {
    if ((Test-TableWriteReference $content $table) -and ($writeAllowedTables -notcontains $table)) {
      Add-Failure "$serviceName writes table '$table' outside its shared DB write allowlist"
    }
  }
}

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "Shared DB ownership contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "Shared DB ownership contract passed: $($serviceAllowList.Count) services" -ForegroundColor Green
