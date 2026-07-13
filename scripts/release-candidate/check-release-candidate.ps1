param(
  [switch]$RunFullQuality,
  [switch]$RunSmoke,
  [string]$BaseUrl = $(if ($env:BASE_URL) { $env:BASE_URL } else { "http://localhost:8080" })
)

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
  $resolved = Resolve-RepoPath $Path
  if (-not (Test-Path $resolved)) {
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

function Assert-PackageScript {
  param(
    [Parameter(Mandatory = $true)][string]$PackagePath,
    [Parameter(Mandatory = $true)][string[]]$Scripts
  )

  $resolved = Resolve-RepoPath $PackagePath
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing package file: $PackagePath"
    return
  }

  $package = Get-Content -Raw -Path $resolved | ConvertFrom-Json
  foreach ($script in $Scripts) {
    if (-not $package.scripts.PSObject.Properties.Name.Contains($script)) {
      Add-Failure "$PackagePath missing npm script: $script"
    }
  }
}

function Invoke-CheckedStep {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][scriptblock]$Command
  )

  Write-Host ""
  Write-Host "==> $Name" -ForegroundColor Cyan
  $global:LASTEXITCODE = 0
  & $Command
  if ($LASTEXITCODE -ne 0) {
    throw "$Name failed with exit code $LASTEXITCODE"
  }
}

function Invoke-NativeCommand {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][scriptblock]$Command
  )

  & $Command
  if ($LASTEXITCODE -ne 0) {
    throw "$Name failed with exit code $LASTEXITCODE"
  }
}

function Invoke-RepoRootStep {
  param([Parameter(Mandatory = $true)][scriptblock]$Command)

  Push-Location $RepoRoot
  try {
    & $Command
  } finally {
    Pop-Location
  }
}

Write-Host "Release candidate readiness preflight" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

$requiredDocs = @(
  "docs/release-candidate-integration-hardening-v1.md",
  "docs/release-hardening-before-msa-v1.md",
  "docs/ops-validation-simulation-v1.md",
  "docs/open-operations-checklist-v1.md",
  "docs/msa-readiness-v1.md",
  "docs/msa-local-docker-compose-v1.md",
  "docs/msa-db-ownership-v1.md",
  "docs/msa-db-ownership-split-v1.md",
  "docs/msa-db-ownership-map-v1.json",
  "docs/msa-direct-db-join-removal-plan-v1.md",
  "docs/msa-event-db-boundary-v2.md",
  "docs/msa-event-saga-transition-v1.md",
  "docs/msa-operational-readiness-v2.md",
  "docs/msa-service-ownership-cutover-v2.md",
  "docs/msa-ops-security-ci-finalization-v1.md",
  "docs/msa-gateway-operational-independence-v1.md",
  "docs/msa-kafka-v2-cutover.md",
  "docs/msa-kafka-ops-recovery-v1.md",
  "docs/msa-data-routing-security-ops-v1.md",
  "docs/msa-routing-kafka-ops-v1.md",
  "docs/msa-populated-cutover-rehearsal-v1.md",
  "docs/browser-release-e2e-v1.md",
  "docs/production-integration-readiness-v1.md",
  "docs/virtual-stadium-operational-validation-v1.md",
  "docs/release-candidate-final-signoff-v1.md",
  "docs/msa-kafka-topics-v2.json",
  "docs/msa-event-contracts-v1.json",
  "docs/msa-domain-dependency-baseline.json",
  "docs/time-dependency-baseline.json",
  "docs/api-dto-sync-checklist.md",
  "docs/api-contract-map.json",
  "docs/docker-usage.md",
  "docs/coverage-roadmap.md"
)
foreach ($path in $requiredDocs) {
  Assert-PathExists $path
}

$requiredScripts = @(
  "scripts/ops-simulation/seed-local-simulation.ps1",
  "scripts/ops-simulation/seed-local-simulation.sql",
  "scripts/ops-simulation/smoke-check.ps1",
  "scripts/release-candidate/check-virtual-stadium-seat-seed.ps1",
  "scripts/release-candidate/check-production-integrations.ps1",
  "scripts/release-candidate/check-virtual-stadium-operational-data.ps1",
  "scripts/release-candidate/virtual-stadium-operational-data.sql",
  "scripts/release-candidate/seat-query-performance-review.sql",
  "scripts/spec/check-api-dto-sync.ps1",
  "scripts/spec/check-domain-dependency-baseline.ps1",
  "scripts/spec/check-time-dependency-baseline.ps1",
  "scripts/spec/check-msa-readiness.ps1",
  "scripts/msa-local/check-compose-local.ps1",
  "scripts/msa/check-event-db-boundary.ps1",
  "scripts/msa/check-event-saga-transition.ps1",
  "scripts/msa/check-direct-db-join-debt.ps1",
  "scripts/msa/check-msa-service-quality.ps1",
  "scripts/msa/check-msa-operational-readiness.ps1",
  "scripts/msa/check-service-ownership-cutover.ps1",
  "scripts/msa/check-msa-ops-security-ci-finalization.ps1",
  "scripts/msa/check-gateway-operational-independence.ps1",
  "scripts/msa/check-kafka-msa-v2-cutover.ps1",
  "scripts/msa/check-kafka-ops-recovery.ps1",
  "scripts/msa/check-msa-data-routing-security-ops.ps1",
  "scripts/msa/check-msa-routing-kafka-ops.ps1",
  "scripts/msa/check-service-schema-boundary.ps1",
  "scripts/msa/check-shared-db-ownership.ps1",
  "scripts/msa-db/seed-populated-cutover-fixture.sql",
  "scripts/msa-db/seed-populated-cutover-fixture.ps1",
  "scripts/msa-db/rehearse-populated-cutover.ps1"
)
foreach ($path in $requiredScripts) {
  Assert-PathExists $path
}

$requiredOperationalAssets = @(
  "ops/production-integrations.env.example"
)
foreach ($path in $requiredOperationalAssets) {
  Assert-PathExists $path
}

Assert-TextContains "backend/.env.example" @(
  "JWT_SECRET=",
  "REDIS_SSL_ENABLED=",
  "TRAFFIC_QUEUE_TOKEN_SECRET=",
  "PAYMENT_WEBHOOK_SECRET=",
  "PAYMENT_CHECKOUT_TOKEN_SECRET=",
  "TICKET_QR_SECRET=",
  "NOTIFICATION_EMAIL_ENABLED=",
  "NOTIFICATION_SMS_ENABLED=",
  "NOTIFICATION_REQUEST_OUTBOX_SCAN_MS=",
  "NOTIFICATION_REQUEST_OUTBOX_PROCESSING_TIMEOUT_SECONDS=",
  "NOTIFICATION_BACKEND_LOCAL_OUTBOX_PROCESSING_ENABLED=",
  "NOTIFICATION_BACKEND_LOCAL_DELIVERY_ENABLED=",
  "NOTIFICATION_SERVICE_BASE_URL=",
  "NOTIFICATION_INTERNAL_API_TOKEN=",
  "NOTIFICATION_INTERNAL_API_TOKEN_HEADER=",
  "REPORTING_SERVICE_BASE_URL=",
  "REPORTING_INTERNAL_API_TOKEN=",
  "REPORTING_INTERNAL_API_TOKEN_HEADER=",
  "PAYMENT_SERVICE_BASE_URL=",
  "PAYMENT_INTERNAL_API_TOKEN=",
  "PAYMENT_INTERNAL_API_TOKEN_HEADER=",
  "INTERNAL_SERVICE_CONNECT_TIMEOUT=",
  "INTERNAL_SERVICE_READ_TIMEOUT="
)

Assert-TextContains "frontend/.env.example" @(
  "VITE_API_BASE_URL=",
  "VITE_WS_BASE_URL=",
  "VITE_CAPTCHA_ENABLED=",
  "VITE_CAPTCHA_SITE_KEY="
)

Assert-TextContains "compose.local.env.example" @(
  "COMPOSE_NETWORK_NAME=",
  "BACKEND_PORT=",
  "FRONTEND_PORT=",
  "GATEWAY_BIND_ADDRESS=",
  "GATEWAY_PORT=",
  "DB_HOST=",
  "REDIS_HOST=",
  "REDIS_SSL_ENABLED=",
  "JWT_SECRET=",
  "PAYMENT_CHECKOUT_TOKEN_SECRET=",
  "TICKET_QR_SECRET=",
  "NOTIFICATION_SERVICE_IMAGE=",
  "REPORTING_SERVICE_IMAGE=",
  "PAYMENT_SERVICE_IMAGE=",
  "RESERVATION_SERVICE_IMAGE=",
  "TICKET_SERVICE_IMAGE=",
  "NOTIFICATION_DB_SCHEMA=",
  "REPORTING_DB_SCHEMA=",
  "PAYMENT_DB_SCHEMA=",
  "RESERVATION_DB_SCHEMA=",
  "TICKET_DB_SCHEMA=",
  "NOTIFICATION_INTERNAL_API_TOKEN=",
  "NOTIFICATION_INTERNAL_API_TOKEN_HEADER=",
  "REPORTING_INTERNAL_API_TOKEN=",
  "REPORTING_INTERNAL_API_TOKEN_HEADER=",
  "PAYMENT_INTERNAL_API_TOKEN=",
  "PAYMENT_INTERNAL_API_TOKEN_HEADER=",
  "RESERVATION_INTERNAL_API_TOKEN=",
  "RESERVATION_INTERNAL_API_TOKEN_HEADER=",
  "TICKET_INTERNAL_API_TOKEN=",
  "TICKET_INTERNAL_API_TOKEN_HEADER=",
  "NOTIFICATION_REQUEST_OUTBOX_SCAN_MS=",
  "NOTIFICATION_REQUEST_OUTBOX_PROCESSING_TIMEOUT_SECONDS=",
  "NOTIFICATION_BACKEND_LOCAL_OUTBOX_PROCESSING_ENABLED=",
  "NOTIFICATION_BACKEND_LOCAL_DELIVERY_ENABLED=",
  "REPORTING_QUERY_TIMEOUT_SECONDS=",
  "REPORTING_DEFAULT_OPEN_MINUTES_BEFORE_GAME=",
  "REPORTING_DEFAULT_CLOSE_MINUTES_BEFORE_GAME=",
  "PAYMENT_QUERY_TIMEOUT_SECONDS=",
  "RESERVATION_QUERY_TIMEOUT_SECONDS=",
  "TICKET_QUERY_TIMEOUT_SECONDS=",
  "INTERNAL_SERVICE_CONNECT_TIMEOUT=",
  "INTERNAL_SERVICE_READ_TIMEOUT=",
  "NOTIFICATION_SERVICE_BASE_URL=",
  "REPORTING_SERVICE_BASE_URL=",
  "PAYMENT_SERVICE_BASE_URL=",
  "RESERVATION_SERVICE_BASE_URL=",
  "TICKET_SERVICE_BASE_URL=",
  "KAFKA_PORT=",
  "KAFKA_BOOTSTRAP_SERVERS=",
  "MSA_KAFKA_RELAY_ENABLED=",
  "MSA_KAFKA_CONSUMER_ENABLED=",
  "PAYMENT_EVENTS_TOPIC=",
  "RESERVATION_EVENTS_TOPIC=",
  "TICKET_EVENTS_TOPIC=",
  "NOTIFICATION_KAFKA_TOPICS=",
  "REPORTING_KAFKA_TOPICS=",
  "VITE_API_BASE_URL="
)

Assert-TextContains "docker-compose.yml" @(
  "com.ticketwar.boundary",
  "condition: service_healthy",
  "INTERNAL_SERVICE_CONNECT_TIMEOUT",
  "INTERNAL_SERVICE_READ_TIMEOUT",
  "PAYMENT_DB_SCHEMA",
  "RESERVATION_DB_SCHEMA",
  "TICKET_DB_SCHEMA",
  "NOTIFICATION_DB_SCHEMA",
  "REPORTING_DB_SCHEMA",
  "healthcheck:",
  "ticket-war-local",
  "notification-service",
  "reporting-service",
  "payment-service",
  "reservation-service",
  "ticket-service",
  "gateway",
  "kafka",
  "KAFKA_BOOTSTRAP_SERVERS",
  "MSA_KAFKA_RELAY_ENABLED",
  "MSA_KAFKA_CONSUMER_ENABLED"
)

Assert-TextContains "backend/build.gradle" @(
  "com.diffplug.spotless",
  "com.github.spotbugs",
  "jacocoTestCoverageVerification"
)

Assert-PackageScript "frontend/package.json" @(
  "lint",
  "typecheck",
  "test:coverage",
  "build",
  "test:e2e",
  "test:a11y",
  "test:browser-e2e"
)

Assert-TextContains ".github/workflows/ci.yml" @(
  "Backend Format, Static Analysis, Test & Coverage",
  "Frontend Lint, Typecheck, Test & Build",
  "Secret Scan (gitleaks)",
  "API DTO Contract Check",
  "Release Candidate Readiness Check",
  "MSA Service Quality",
  "MSA Docker Build",
  "Check shared DB ownership contract",
  "Check Kafka MSA v2 cutover contract",
  "Check Kafka ops recovery contract"
)

Assert-TextContains ".github/workflows/quality-stability.yml" @(
  "Backend Time & Concurrency Smoke",
  "Frontend E2E & Accessibility Smoke",
  "Browser Release Candidate Smoke",
  "playwright install --with-deps chromium"
)

Assert-TextContains "docs/release-candidate-integration-hardening-v1.md" @(
  "사용자 핵심 플로우",
  "관리자 핵심 플로우",
  "로컬 실행 환경",
  "CI 품질 게이트",
  "MSA 운영 전환 점검",
  "릴리즈 후보 판정"
)

Assert-TextContains "docs/release-hardening-before-msa-v1.md" @(
  "릴리즈 후보 QA",
  "대량 좌석 성능 점검",
  "API 계약 정리",
  "도메인 경계",
  "MSA 분리 우선순위",
  "시간 의존성 기준선",
  "seat-query-performance-review.sql"
)

Assert-TextContains "backend/src/main/resources/db/migration/V37__seed_virtual_stadium_seat_templates.sql" @(
  "잠실형 가상 좌석 템플릿",
  "창원형 가상 좌석 템플릿",
  "generate_series(1, l.row_count)",
  "ON CONFLICT (game_id, section, row_label, seat_number) DO NOTHING"
)

Assert-TextContains "scripts/release-candidate/seat-query-performance-review.sql" @(
  "EXPLAIN (ANALYZE, BUFFERS)",
  "좌석 구역/상태 조회 플랜",
  "특정 구역 좌석 목록 조회 플랜",
  "활성 예약 조회 플랜",
  "결제/환불 조회 플랜"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "Release candidate preflight failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Invoke-CheckedStep "API DTO sync map" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/spec/check-api-dto-sync.ps1")
  }
}

Invoke-CheckedStep "MSA readiness contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/spec/check-msa-readiness.ps1")
  }
}

Invoke-CheckedStep "MSA local compose contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa-local/check-compose-local.ps1")
  }
}

Invoke-CheckedStep "MSA service quality contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-msa-service-quality.ps1")
  }
}

Invoke-CheckedStep "Shared DB ownership contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-shared-db-ownership.ps1")
  }
}

Invoke-CheckedStep "MSA service schema boundary contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-service-schema-boundary.ps1")
  }
}

Invoke-CheckedStep "MSA direct DB JOIN debt contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-direct-db-join-debt.ps1")
  }
}

Invoke-CheckedStep "MSA event/DB boundary contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-event-db-boundary.ps1")
  }
}

Invoke-CheckedStep "MSA event/Saga transition contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-event-saga-transition.ps1")
  }
}

Invoke-CheckedStep "MSA operational readiness contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-msa-operational-readiness.ps1")
  }
}

Invoke-CheckedStep "MSA service ownership cutover contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-service-ownership-cutover.ps1")
  }
}

Invoke-CheckedStep "MSA ops/security/CI finalization contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-msa-ops-security-ci-finalization.ps1")
  }
}

Invoke-CheckedStep "MSA gateway operational independence contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-gateway-operational-independence.ps1")
  }
}

Invoke-CheckedStep "Kafka MSA v2 cutover contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-kafka-msa-v2-cutover.ps1")
  }
}

Invoke-CheckedStep "Kafka ops recovery contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-kafka-ops-recovery.ps1")
  }
}

Invoke-CheckedStep "MSA Public API/Saga cutover contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-public-api-saga-cutover.ps1")
  }
}

Invoke-CheckedStep "MSA full runtime cutover contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-full-runtime-cutover.ps1")
  }
}

Invoke-CheckedStep "MSA data/routing/security operations contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-msa-data-routing-security-ops.ps1")
  }
}

Invoke-CheckedStep "MSA routing/Kafka operations contract" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/msa/check-msa-routing-kafka-ops.ps1")
  }
}

Invoke-CheckedStep "Domain dependency baseline" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/spec/check-domain-dependency-baseline.ps1")
  }
}

Invoke-CheckedStep "Time dependency baseline" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/spec/check-time-dependency-baseline.ps1")
  }
}

Invoke-CheckedStep "Virtual stadium seat seed" {
  Invoke-RepoRootStep {
    & (Resolve-RepoPath "scripts/release-candidate/check-virtual-stadium-seat-seed.ps1")
  }
}

if ($RunSmoke) {
  Invoke-CheckedStep "Local API smoke check" {
    Invoke-RepoRootStep {
      & (Resolve-RepoPath "scripts/ops-simulation/smoke-check.ps1") -BaseUrl $BaseUrl
    }
  }
}

if ($RunFullQuality) {
  Invoke-CheckedStep "Backend quality gate" {
    Push-Location (Resolve-RepoPath "backend")
    try {
      if ($env:OS -eq "Windows_NT" -or $IsWindows) {
        Invoke-NativeCommand "Backend Gradle quality gate" {
          & .\gradlew.bat spotlessCheck spotbugsMain test jacocoTestCoverageVerification "-PjacocoMinLineCoverage=0.22" --no-daemon
        }
      } else {
        Invoke-NativeCommand "Backend Gradle quality gate" {
          & ./gradlew spotlessCheck spotbugsMain test jacocoTestCoverageVerification "-PjacocoMinLineCoverage=0.22" --no-daemon
        }
      }
    } finally {
      Pop-Location
    }
  }

  Invoke-CheckedStep "Frontend quality gate" {
    Push-Location (Resolve-RepoPath "frontend")
    try {
      Invoke-NativeCommand "npm run lint" { npm run lint }
      Invoke-NativeCommand "npm run typecheck" { npm run typecheck }
      Invoke-NativeCommand "npm run test:coverage" { npm run test:coverage }
      Invoke-NativeCommand "npm run build" { npm run build }
    } finally {
      Pop-Location
    }
  }
}

Write-Host ""
Write-Host "Release candidate readiness preflight passed." -ForegroundColor Green
Write-Host "Optional full run: powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1 -RunFullQuality"
Write-Host "Optional local smoke: powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1 -RunSmoke"
