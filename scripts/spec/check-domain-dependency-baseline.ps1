param(
  [string]$SourceRoot = "backend/src/main/java/com/ticketwar/backend",
  [string]$BaselinePath = "docs/msa-domain-dependency-baseline.json",
  [switch]$UpdateBaseline
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")

function Resolve-RepoPath {
  param([Parameter(Mandatory = $true)][string]$Path)
  return Join-Path $RepoRoot $Path
}

$coreDomains = @(
  "reservation",
  "payment",
  "ticket",
  "notification",
  "pricing",
  "membership",
  "reporting",
  "game",
  "resale",
  "groupbooking",
  "specialbooking",
  "bookingops"
)

$sourceRootPath = Resolve-RepoPath $SourceRoot
$baselineFilePath = Resolve-RepoPath $BaselinePath

if (-not (Test-Path $sourceRootPath)) {
  Write-Host "Domain dependency check failed:" -ForegroundColor Red
  Write-Host " - Source root not found: $SourceRoot" -ForegroundColor Red
  exit 1
}

$edgeImports = @{}
$edgeFiles = @{}
$edgeImportUsages = @{}
$javaFiles = Get-ChildItem -Path $sourceRootPath -Recurse -Filter "*.java"

foreach ($file in $javaFiles) {
  $relativePath = $file.FullName.Substring($sourceRootPath.Length).TrimStart("\", "/")
  $sourceDomain = ($relativePath -split "[\\/]", 2)[0]
  if ($coreDomains -notcontains $sourceDomain) {
    continue
  }

  $content = Get-Content -Path $file.FullName
  foreach ($line in $content) {
    if ($line -match "^\s*import\s+com\.ticketwar\.backend\.([a-zA-Z0-9]+)\.([A-Za-z0-9_.*]+)") {
      $targetDomain = $Matches[1]
      if ($coreDomains -notcontains $targetDomain -or $sourceDomain -eq $targetDomain) {
        continue
      }

      $edgeKey = "$sourceDomain->$targetDomain"
      if (-not $edgeImports.ContainsKey($edgeKey)) {
        $edgeImports[$edgeKey] = New-Object System.Collections.Generic.HashSet[string]
        $edgeFiles[$edgeKey] = New-Object System.Collections.Generic.HashSet[string]
        $edgeImportUsages[$edgeKey] = New-Object System.Collections.Generic.HashSet[string]
      }
      [void]$edgeImports[$edgeKey].Add($line.Trim())
      [void]$edgeFiles[$edgeKey].Add($relativePath)
      [void]$edgeImportUsages[$edgeKey].Add("$relativePath::$($line.Trim())")
    }
  }
}

$edges =
  $edgeImports.Keys |
  Sort-Object |
  ForEach-Object {
    [pscustomobject]@{
      edge = $_
      fileCount = $edgeFiles[$_].Count
      importCount = $edgeImportUsages[$_].Count
      uniqueImportCount = $edgeImports[$_].Count
      files = @($edgeFiles[$_] | Sort-Object)
      imports = @($edgeImports[$_] | Sort-Object)
    }
  }

if ($UpdateBaseline) {
  $baseline = [pscustomobject]@{
    version = 1
    description = "MSA 전환 전 도메인 직접 import 기준선. 새 직접 의존이 늘어나면 port/interface 또는 event 전환 후보로 검토한다."
    generatedFrom = $SourceRoot
    coreDomains = $coreDomains
    edges = $edges
  }
  $json = $baseline | ConvertTo-Json -Depth 8
  $json = $json -replace "\\u003e", ">"
  $json | Set-Content -Path $baselineFilePath -Encoding UTF8
  Write-Host "Domain dependency baseline updated: $BaselinePath ($($edges.Count) edges)" -ForegroundColor Green
  exit 0
}

if (-not (Test-Path $baselineFilePath)) {
  Write-Host "Domain dependency check failed:" -ForegroundColor Red
  Write-Host " - Baseline not found: $BaselinePath" -ForegroundColor Red
  Write-Host " - To create it: powershell -ExecutionPolicy Bypass -File scripts/spec/check-domain-dependency-baseline.ps1 -UpdateBaseline" -ForegroundColor Yellow
  exit 1
}

$baseline = Get-Content -Raw -Path $baselineFilePath | ConvertFrom-Json
$allowed = @{}
$allowedFileCounts = @{}
foreach ($edge in $baseline.edges) {
  $allowed[$edge.edge] = [int]$edge.importCount
  $allowedFileCounts[$edge.edge] = [int]$edge.fileCount
}

$failures = New-Object System.Collections.Generic.List[string]

foreach ($edge in $edges) {
  if (-not $allowed.ContainsKey($edge.edge)) {
    $failures.Add("New direct domain dependency detected: $($edge.edge) ($($edge.importCount) imports)")
    continue
  }
  if ([int]$edge.fileCount -gt [int]$allowedFileCounts[$edge.edge]) {
    $failures.Add("Direct domain dependency file usage grew: $($edge.edge) currentFiles=$($edge.fileCount), baselineFiles=$($allowedFileCounts[$edge.edge])")
  }
  if ([int]$edge.importCount -gt [int]$allowed[$edge.edge]) {
    $failures.Add("Direct domain dependency grew: $($edge.edge) current=$($edge.importCount), baseline=$($allowed[$edge.edge])")
  }
}

foreach ($baselineEdge in $allowed.Keys) {
  if ($edgeImports.ContainsKey($baselineEdge)) {
    continue
  }
  Write-Host "Domain dependency improved: $baselineEdge removed" -ForegroundColor DarkGreen
}

if ($failures.Count -gt 0) {
  Write-Host "Domain dependency check failed:" -ForegroundColor Red
  foreach ($failure in $failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  Write-Host "If this dependency is intentional, update docs/msa-readiness-v1.md and refresh the baseline deliberately." -ForegroundColor Yellow
  exit 1
}

Write-Host "Domain dependency check passed: $($edges.Count) direct dependency edges are within baseline" -ForegroundColor Green
