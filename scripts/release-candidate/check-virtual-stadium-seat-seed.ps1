param(
  [string]$SeedPath = "backend/src/main/resources/db/migration/V37__seed_virtual_stadium_seat_templates.sql"
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")

function Resolve-RepoPath {
  param([Parameter(Mandatory = $true)][string]$Path)
  return Join-Path $RepoRoot $Path
}

$failures = New-Object System.Collections.Generic.List[string]
$resolvedSeedPath = Resolve-RepoPath $SeedPath

if (-not (Test-Path $resolvedSeedPath)) {
  Write-Host "Virtual stadium seat seed check failed:" -ForegroundColor Red
  Write-Host " - Missing seed migration: $SeedPath" -ForegroundColor Red
  exit 1
}

$seed = Get-Content -Raw -Path $resolvedSeedPath

$requiredTemplates = @(
  "잠실형 가상 좌석 템플릿",
  "문학형 가상 좌석 템플릿",
  "수원형 가상 좌석 템플릿",
  "고척돔형 가상 좌석 템플릿",
  "대구형 가상 좌석 템플릿",
  "사직형 가상 좌석 템플릿",
  "광주형 가상 좌석 템플릿",
  "대전형 가상 좌석 템플릿",
  "창원형 가상 좌석 템플릿"
)

$requiredStadiums = @(
  "잠실 야구장",
  "인천 SSG 랜더스필드",
  "수원 KT위즈파크",
  "고척 스카이돔",
  "대구 삼성라이온즈파크",
  "부산 사직야구장",
  "광주 기아챔피언스필드",
  "대전 한화생명볼파크",
  "창원 NC파크"
)

$requiredSections = @(
  "중앙 테이블석 101구역",
  "1루 응원지정석 201구역",
  "1루 응원지정석 202구역",
  "3루 응원지정석 301구역",
  "3루 응원지정석 302구역",
  "1루 스카이존 401구역",
  "1루 스카이존 402구역",
  "3루 스카이존 501구역",
  "3루 스카이존 502구역",
  "외야 자유석 601구역",
  "외야 자유석 602구역",
  "가족석 701구역",
  "휠체어석 801구역"
)

$requiredTerms = @(
  "CURRENT_DATE",
  "generate_series(1, l.row_count)",
  "generate_series(1, l.seats_per_row)",
  "CHR(64 + row_no)",
  "DELETE FROM seats",
  "ON CONFLICT (game_id, section, row_label, seat_number) DO NOTHING",
  "GREATEST(1000, l.base_price + vs.price_delta)",
  "'RESERVED'",
  "'BLOCKED'",
  "'AVAILABLE'"
)

foreach ($template in $requiredTemplates) {
  if ($seed -notmatch [regex]::Escape($template)) {
    $failures.Add("Seed migration missing virtual template: $template")
  }
}

foreach ($stadium in $requiredStadiums) {
  if ($seed -notmatch [regex]::Escape($stadium)) {
    $failures.Add("Seed migration missing virtual stadium: $stadium")
  }
}

foreach ($section in $requiredSections) {
  if ($seed -notmatch [regex]::Escape($section)) {
    $failures.Add("Seed migration missing virtual seat section: $section")
  }
}

foreach ($term in $requiredTerms) {
  if ($seed -notmatch [regex]::Escape($term)) {
    $failures.Add("Seed migration missing required SQL rule: $term")
  }
}

if ($failures.Count -gt 0) {
  Write-Host "Virtual stadium seat seed check failed:" -ForegroundColor Red
  foreach ($failure in $failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host "Virtual stadium seat seed check passed: $($requiredTemplates.Count) templates, $($requiredSections.Count) sections" -ForegroundColor Green
