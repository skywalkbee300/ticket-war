param(
  [string]$BaseUrl = $(if ($env:GATEWAY_BASE_URL) { $env:GATEWAY_BASE_URL } else { "http://localhost:18080" })
)

$ErrorActionPreference = "Stop"

function Assert-Status {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][int]$ExpectedStatus
  )

  $uri = $BaseUrl.TrimEnd("/") + $Path
  try {
    $response = Invoke-WebRequest -Uri $uri -Method Get -UseBasicParsing
    $actualStatus = [int]$response.StatusCode
  } catch {
    if ($null -eq $_.Exception.Response) {
      throw
    }
    $actualStatus = [int]$_.Exception.Response.StatusCode
  }

  if ($actualStatus -ne $ExpectedStatus) {
    throw "$Path returned $actualStatus; expected $ExpectedStatus."
  }
  Write-Host "PASS $Path -> $actualStatus" -ForegroundColor Green
}

Write-Host "Gateway cutover smoke: $BaseUrl" -ForegroundColor Cyan
Assert-Status -Path "/health" -ExpectedStatus 200
Assert-Status -Path "/api/v1/health" -ExpectedStatus 200
Assert-Status -Path "/internal" -ExpectedStatus 404
Assert-Status -Path "/internal/payments/pay_test" -ExpectedStatus 404
Assert-Status -Path "/api/v1/admin/reports/ops/dashboard" -ExpectedStatus 401

Write-Host "Gateway cutover smoke passed." -ForegroundColor Green
