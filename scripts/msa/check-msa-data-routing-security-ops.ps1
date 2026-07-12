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

function Assert-TextNotContains {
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
    if ($content -match [regex]::Escape($term)) {
      Add-Failure "$Path must not contain '$term'"
    }
  }
}

Write-Host "MSA data/routing/security operations check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

$requiredPaths = @(
  "docker-compose.msa-isolated.yml",
  "docker-compose.gateway-cutover.yml",
  "gateway/nginx.cutover.conf",
  "docs/msa-data-routing-security-ops-v1.md",
  "scripts/msa-db/backfill-isolated-databases.ps1",
  "scripts/msa-db/verify-isolated-databases.ps1",
  "scripts/msa/smoke-gateway-cutover.ps1"
)
foreach ($path in $requiredPaths) {
  Assert-PathExists $path
}

$services = @(
  @{ Name = "payment-service"; Prefix = "PAYMENT"; Package = "paymentservice"; Migration = "V1__init_payment_service.sql" },
  @{ Name = "reservation-service"; Prefix = "RESERVATION"; Package = "reservationservice"; Migration = "V1__init_reservation_service.sql" },
  @{ Name = "ticket-service"; Prefix = "TICKET"; Package = "ticketservice"; Migration = "V1__init_ticket_service.sql" },
  @{ Name = "notification-service"; Prefix = "NOTIFICATION"; Package = "notificationservice"; Migration = "V1__init_notification_service.sql" },
  @{ Name = "reporting-service"; Prefix = "REPORTING"; Package = "reportingservice"; Migration = "V1__init_reporting_service.sql" }
)

foreach ($service in $services) {
  $name = $service.Name
  $prefix = $service.Prefix
  $package = $service.Package
  $migrationPath = "$name/src/main/resources/db/migration/$($service.Migration)"
  Assert-PathExists $migrationPath
  Assert-TextContains "$name/build.gradle" @(
    "spring-boot-starter-flyway",
    "flyway-database-postgresql"
  )
  Assert-TextContains "$name/src/main/resources/application.yml" @(
    "${prefix}_DB_URL",
    "${prefix}_DB_NAME",
    "${prefix}_FLYWAY_ENABLED",
    "${prefix}_INTERNAL_API_PREVIOUS_TOKEN",
    "default-schema"
  )
  Assert-TextContains "$name/src/main/java/com/ticketwar/$package/config/InternalApiTokenProperties.java" @(
    "previousToken",
    "MessageDigest.isEqual",
    "matches(String candidate)"
  )
  Assert-TextContains "$name/src/main/java/com/ticketwar/$package/config/InternalApiTokenFilter.java" @(
    "properties.matches(token)",
    "SERVICE_UNAVAILABLE",
    "UNAUTHORIZED"
  )
}

Assert-TextContains "docker-compose.msa-isolated.yml" @(
  "payment-db:",
  "reservation-db:",
  "ticket-db:",
  "notification-db:",
  "reporting-db:",
  'PAYMENT_FLYWAY_ENABLED: "true"',
  'RESERVATION_FLYWAY_ENABLED: "true"',
  'TICKET_FLYWAY_ENABLED: "true"',
  'NOTIFICATION_FLYWAY_ENABLED: "true"',
  'REPORTING_FLYWAY_ENABLED: "true"',
  "MSA_ISOLATED_PAYMENT_ENABLED",
  "MSA_ISOLATED_RESERVATION_ENABLED",
  "MSA_ISOLATED_TICKET_ENABLED"
)

Assert-TextContains "scripts/msa-db/backfill-isolated-databases.ps1" @(
  "postgres_fdw",
  "ticket-war-payment-db",
  "ticket-war-reservation-db",
  "ticket-war-ticket-db",
  "ticket-war-notification-db",
  "ticket-war-reporting-db",
  "ON CONFLICT",
  "reporting_payments",
  "reservation_seat_inventory"
)
Assert-TextContains "scripts/msa-db/verify-isolated-databases.ps1" @(
  "ticket-war-payment-db",
  "ticket-war-reservation-db",
  "ticket-war-ticket-db",
  "notification_user_contacts",
  "reporting_games",
  "count mismatch"
)
Assert-TextContains "scripts/msa/smoke-gateway-cutover.ps1" @(
  "/api/v1/health",
  "/internal",
  "ExpectedStatus 404"
)

Assert-TextContains "reservation-service/src/main/java/com/ticketwar/reservationservice/reservation/repository/JdbcReservationCommandStore.java" @(
  "reservation_seat_inventory",
  "upsertSnapshot"
)
Assert-TextNotContains "reservation-service/src/main/java/com/ticketwar/reservationservice/reservation/repository/JdbcReservationCommandStore.java" @(
  "JOIN seats",
  "UPDATE seats"
)

Assert-TextContains "reporting-service/src/main/java/com/ticketwar/reportingservice/reporting/repository/ReportingJdbcReadRepository.java" @(
  "reporting_games",
  "reporting_seats",
  "reporting_payments",
  "reporting_operational_failures"
)
Assert-TextNotContains "reporting-service/src/main/java/com/ticketwar/reportingservice/reporting/repository/ReportingJdbcReadRepository.java" @(
  "FROM games",
  "FROM payments",
  "JOIN reservations",
  "JOIN seats"
)
Assert-TextContains "reporting-service/src/main/java/com/ticketwar/reportingservice/msa/kafka/KafkaReportingEventConsumer.java" @(
  "ReportingEventProjectionStore",
  "projectionStore.project(event)"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/paymentservice/ExternalPaymentServiceClient.java" @(
  "/internal/payments/snapshots",
  "syncSnapshot"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/reservationservice/ExternalReservationServiceClient.java" @(
  "/internal/reservations/snapshots",
  "syncSnapshot"
)

Assert-TextContains "gateway/nginx.cutover.conf" @(
  "location = /internal",
  "location /internal/",
  "return 404",
  "location ^~ /api/v1/payments/",
  "location ^~ /api/v1/tickets/",
  "location ^~ /api/v1/reservations/",
  "location ^~ /api/v1/admin/reports/",
  "X-MSA-Route-Owner"
)
Assert-TextContains "docker-compose.gateway-public.yml" @(
  "backend:",
  "frontend:",
  "kafka:",
  "postgres:",
  "redis:",
  "ports: !reset []"
)
Assert-TextContains "docker-compose.gateway-cutover.yml" @(
  "nginx.cutover.conf",
  "MSA_PAYMENT_ENABLED",
  "MSA_RESERVATION_ENABLED",
  "MSA_TICKET_ENABLED"
)

$ownershipPath = Resolve-RepoPath "docs/msa-db-ownership-map-v1.json"
if (Test-Path $ownershipPath) {
  $ownership = Get-Content -Raw -Path $ownershipPath | ConvertFrom-Json
  foreach ($entry in $ownership.services.PSObject.Properties) {
    $targets = @(
      $entry.Value.directJoinRemovalTarget |
        Where-Object { $null -ne $_ -and -not [string]::IsNullOrWhiteSpace([string]$_) }
    )
    if ($targets.Count -gt 0) {
      Add-Failure "$($entry.Name) still declares directJoinRemovalTarget: $($targets -join ', ')"
    }
  }
}

Assert-TextContains "docs/msa-data-routing-security-ops-v1.md" @(
  "Shared compatibility mode",
  "Isolated database shadow mode",
  "BFF cutover mode",
  "Backfill Verification",
  "Rollback route profile",
  "token rotation",
  "mTLS readiness",
  "Deployment Order"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA data/routing/security operations check failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA data/routing/security operations check passed: 5 isolated service databases" -ForegroundColor Green
