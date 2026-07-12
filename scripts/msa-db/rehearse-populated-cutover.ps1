param(
  [switch]$SkipSeed,
  [switch]$SkipGatewaySmoke,
  [switch]$AllowDataMutation,
  [string]$GatewayBaseUrl = "http://127.0.0.1:18080"
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")

function Invoke-Step {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][scriptblock]$Command
  )
  Write-Host ""
  Write-Host "==> $Name" -ForegroundColor Cyan
  & $Command
  if ($LASTEXITCODE -ne 0) {
    throw "$Name failed with exit code $LASTEXITCODE"
  }
}

Push-Location $RepoRoot
try {
  if (-not $SkipSeed) {
    if (-not $AllowDataMutation) {
      throw "Populated rehearsal requires -AllowDataMutation unless -SkipSeed is used."
    }
    Invoke-Step "Seed populated source data" {
      & "$PSScriptRoot\seed-populated-cutover-fixture.ps1" -AllowDataMutation
    }
  }

  Invoke-Step "Initial isolated DB backfill" {
    & "$PSScriptRoot\backfill-isolated-databases.ps1"
  }
  Invoke-Step "Repeated isolated DB backfill (idempotency)" {
    & "$PSScriptRoot\backfill-isolated-databases.ps1"
  }
  Invoke-Step "Populated isolated DB verification" {
    & "$PSScriptRoot\verify-isolated-databases.ps1" -RequireDomainData
  }

  if (-not $SkipGatewaySmoke) {
    Invoke-Step "Gateway cutover smoke" {
      & "$RepoRoot\scripts\msa\smoke-gateway-cutover.ps1" -BaseUrl $GatewayBaseUrl
    }
  }
} finally {
  Pop-Location
}

Write-Host ""
Write-Host "Populated MSA cutover rehearsal passed." -ForegroundColor Green
