param(
  [string]$MapPath = "docs/api-contract-map.json"
)

$ErrorActionPreference = "Stop"

function Resolve-RepoPath {
  param([string]$Path)
  return Join-Path (Get-Location) $Path
}

if (-not (Test-Path $MapPath)) {
  Write-Error "API contract map not found: $MapPath"
}

$contracts = Get-Content -Raw -Path $MapPath | ConvertFrom-Json
$failures = New-Object System.Collections.Generic.List[string]

foreach ($contract in $contracts) {
  $backendPath = Resolve-RepoPath $contract.backendFile
  $frontendTypePath = Resolve-RepoPath $contract.frontendTypeFile
  $frontendApiPath = Resolve-RepoPath $contract.frontendApiFile

  if (-not (Test-Path $backendPath)) {
    $failures.Add("[$($contract.name)] missing backend file: $($contract.backendFile)")
    continue
  }
  if (-not (Test-Path $frontendTypePath)) {
    $failures.Add("[$($contract.name)] missing frontend type file: $($contract.frontendTypeFile)")
    continue
  }
  if (-not (Test-Path $frontendApiPath)) {
    $failures.Add("[$($contract.name)] missing frontend api file: $($contract.frontendApiFile)")
    continue
  }

  $backendContent = Get-Content -Raw -Path $backendPath
  $frontendTypeContent = Get-Content -Raw -Path $frontendTypePath
  $frontendApiContent = Get-Content -Raw -Path $frontendApiPath

  if ($backendContent -notmatch "\b(record|class|enum)\s+$([regex]::Escape($contract.backendIdentifier))\b") {
    $failures.Add("[$($contract.name)] backend identifier not found: $($contract.backendIdentifier)")
  }
  if ($frontendTypeContent -notmatch "\b(interface|type)\s+$([regex]::Escape($contract.frontendIdentifier))\b") {
    $failures.Add("[$($contract.name)] frontend type identifier not found: $($contract.frontendIdentifier)")
  }
  if ($frontendApiContent -notmatch [regex]::Escape($contract.frontendIdentifier)) {
    $failures.Add("[$($contract.name)] frontend api does not reference type: $($contract.frontendIdentifier)")
  }
}

if ($failures.Count -gt 0) {
  Write-Host "API DTO sync check failed:" -ForegroundColor Red
  foreach ($failure in $failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host "API DTO sync check passed: $($contracts.Count) contracts"
