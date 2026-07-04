param(
  [string]$SourceRoot = "backend/src/main/java",
  [string]$BaselinePath = "docs/time-dependency-baseline.json",
  [switch]$UpdateBaseline
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")

function Resolve-RepoPath {
  param([Parameter(Mandatory = $true)][string]$Path)
  return Join-Path $RepoRoot $Path
}

function Normalize-RelativePath {
  param([Parameter(Mandatory = $true)][string]$Path)
  return ($Path -replace "\\", "/").TrimStart("/")
}

$sourceRootPath = Resolve-RepoPath $SourceRoot
$baselineFilePath = Resolve-RepoPath $BaselinePath

if (-not (Test-Path $sourceRootPath)) {
  Write-Host "Time dependency check failed:" -ForegroundColor Red
  Write-Host " - Source root not found: $SourceRoot" -ForegroundColor Red
  exit 1
}

$patterns = @(
  @{
    Name = "OffsetDateTime.now()"
    Regex = "OffsetDateTime\.now\(\)"
  },
  @{
    Name = "Instant.now()"
    Regex = "Instant\.now\(\)"
  },
  @{
    Name = "LocalDateTime.now()"
    Regex = "LocalDateTime\.now\(\)"
  },
  @{
    Name = "LocalDate.now()"
    Regex = "LocalDate\.now\(\)"
  },
  @{
    Name = "System.currentTimeMillis()"
    Regex = "System\.currentTimeMillis\(\)"
  }
)

$findings = New-Object System.Collections.Generic.List[object]
$javaFiles = Get-ChildItem -Path $sourceRootPath -Recurse -Filter "*.java"

foreach ($file in $javaFiles) {
  $relativePath = Normalize-RelativePath $file.FullName.Substring($sourceRootPath.Length).TrimStart("\", "/")
  $lines = Get-Content -Path $file.FullName
  for ($index = 0; $index -lt $lines.Count; $index++) {
    $line = $lines[$index]
    foreach ($pattern in $patterns) {
      if ($line -match $pattern.Regex) {
        $findings.Add(
          [pscustomobject]@{
            file = $relativePath
            line = $index + 1
            pattern = $pattern.Name
            code = $line.Trim()
          })
      }
    }
  }
}

$sortedFindings = @($findings | Sort-Object file, line, pattern)

if ($UpdateBaseline) {
  $baseline =
    [pscustomobject]@{
      version = 1
      description = "Clock 미주입 직접 시간 호출 기준선. 새 직접 now 호출이 늘어나면 Clock 또는 time provider 주입을 검토한다."
      generatedFrom = $SourceRoot
      allowedPatterns = @($patterns | ForEach-Object { $_.Name })
      findings = $sortedFindings
    }
  $baseline | ConvertTo-Json -Depth 6 | Set-Content -Path $baselineFilePath -Encoding UTF8
  Write-Host "Time dependency baseline updated: $BaselinePath ($($sortedFindings.Count) findings)" -ForegroundColor Green
  exit 0
}

if (-not (Test-Path $baselineFilePath)) {
  Write-Host "Time dependency check failed:" -ForegroundColor Red
  Write-Host " - Baseline not found: $BaselinePath" -ForegroundColor Red
  Write-Host " - To create it: powershell -ExecutionPolicy Bypass -File scripts/spec/check-time-dependency-baseline.ps1 -UpdateBaseline" -ForegroundColor Yellow
  exit 1
}

$baseline = Get-Content -Raw -Path $baselineFilePath | ConvertFrom-Json
$allowed = New-Object System.Collections.Generic.HashSet[string]
foreach ($finding in $baseline.findings) {
  $normalizedFile = Normalize-RelativePath $finding.file
  [void]$allowed.Add("$($normalizedFile):$($finding.line):$($finding.pattern):$($finding.code)")
}

$failures = New-Object System.Collections.Generic.List[string]
foreach ($finding in $sortedFindings) {
  $key = "$($finding.file):$($finding.line):$($finding.pattern):$($finding.code)"
  if (-not $allowed.Contains($key)) {
    $failures.Add("New direct time dependency: $($finding.file):$($finding.line) [$($finding.pattern)] $($finding.code)")
  }
}

if ($failures.Count -gt 0) {
  Write-Host "Time dependency check failed:" -ForegroundColor Red
  foreach ($failure in $failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  Write-Host "Prefer injecting java.time.Clock. If intentional, document the reason and refresh the baseline deliberately." -ForegroundColor Yellow
  exit 1
}

Write-Host "Time dependency check passed: $($sortedFindings.Count) direct time calls are within baseline" -ForegroundColor Green
