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
  "gateway/nginx.cutover.conf.template",
  "docs/msa-data-routing-security-ops-v1.md",
  "scripts/msa-db/backfill-isolated-databases.ps1",
  "scripts/msa-db/reset-isolated-databases.ps1",
  "scripts/msa-db/verify-isolated-databases.ps1",
  "scripts/msa/smoke-gateway-cutover.ps1",
  "backend/src/main/resources/db/migration/V46__create_shared_msa_projection_compatibility.sql",
  "backend/src/main/resources/db/migration/V47__create_reporting_projection_outbox.sql",
  "reporting-service/src/main/resources/db/migration/V2__add_ticket_and_metadata_projections.sql"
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
  "reporting_tickets",
  "notification_preferences",
  "reservation_seat_inventory",
  "reservation_id_seq"
)
Assert-TextContains "scripts/msa-db/reset-isolated-databases.ps1" @(
  "AllowDataDestruction",
  "ticket-war_payment-db-data",
  "ticket-war_reservation-db-data",
  "ticket-war_ticket-db-data",
  "ticket-war_notification-db-data",
  "ticket-war_reporting-db-data",
  "Shared postgres, redis, kafka, backend, frontend, and gateway data were not removed"
)
Assert-TextContains "scripts/msa-db/verify-isolated-databases.ps1" @(
  "ticket-war-payment-db",
  "ticket-war-reservation-db",
  "ticket-war-ticket-db",
  "notification_user_contacts",
  "reporting_games",
  "count mismatch",
  "payments digest",
  "reservations digest",
  "tickets digest",
  "notification preferences digest",
  "reporting games digest",
  "reporting seats digest",
  "reporting payments digest",
  "reporting tickets digest"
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
Assert-TextContains "reporting-service/src/main/java/com/ticketwar/reportingservice/reporting/controller/ReportingProjectionController.java" @(
  "/internal/reporting/projections",
  "syncGameSnapshot",
  "syncSeatSnapshots",
  "syncOperationalSnapshot"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/reportingservice/ReportingProjectionSyncService.java" @(
  "syncGameAfterCommit",
  "syncSeatsAfterCommit",
  "ReportingProjectionOutbox",
  "SEAT_SYNC_BATCH_SIZE"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/reportingservice/outbox/ReportingProjectionOutboxItemProcessor.java" @(
  "transactionService.claim",
  "client.syncGame",
  "transactionService.markProcessed",
  "transactionService.markFailed"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/reportingservice/outbox/ReportingProjectionOutboxTransactionService.java" @(
  "findByIdForUpdate",
  "Propagation.REQUIRES_NEW",
  "markProcessed",
  "markFailed"
)
Assert-TextContains "backend/src/main/resources/db/migration/V47__create_reporting_projection_outbox.sql" @(
  "reporting_projection_outbox",
  "idx_reporting_projection_outbox_due"
)
Assert-TextContains "backend/src/main/resources/db/migration/V48__harden_projection_delivery_and_operational_metrics.sql" @(
  "notification_preference_projection_outbox",
  "FOR EACH ROW EXECUTE FUNCTION refresh_reporting_notification_failures",
  "FOR EACH ROW EXECUTE FUNCTION refresh_reporting_support_inquiries"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/notification/UserNotificationRequestAdapter.java" @(
  "withRecipientContact",
  ".findById(payload.userId())"
)
Assert-TextContains "backend/src/main/resources/db/migration/V46__create_shared_msa_projection_compatibility.sql" @(
  "notification_user_contacts",
  "reservation_seat_inventory",
  "reporting_games",
  "reporting_tickets",
  "trg_refresh_reporting_notification_failures",
  "trg_refresh_reporting_support_inquiries",
  "trg_sync_reporting_payment_projection"
)

Assert-TextContains "docker-compose.yml" @(
  "PAYMENT_INTERNAL_API_TOKEN",
  "NOTIFICATION_INTERNAL_API_TOKEN",
  "REPORTING_INTERNAL_API_TOKEN",
  "REPORTING_PROJECTION_SYNC_ENABLED",
  "REPORTING_PROJECTION_OUTBOX_SCAN_MS"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/paymentservice/ExternalPaymentServiceClient.java" @(
  "/internal/payments/snapshots",
  "syncSnapshot"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/reservationservice/ExternalReservationServiceClient.java" @(
  "/internal/reservations/snapshots",
  "syncSnapshot"
)

Assert-TextContains "gateway/nginx.cutover.conf.template" @(
  "location = /internal",
  "location /internal/",
  "return 404",
  "auth_request /_gateway/auth/reporting",
  "proxy_pass http://reporting_upstream",
  "REPORTING_INTERNAL_API_TOKEN",
  "location ~ ^/api/v1/payments/[^/]+/receipt$",
  "location ~ ^/api/v1/payments/entry(?:/batch)?$",
  "location ~ ^/api/v1/payments/[^/]+/(success|fail|cancel)$",
  "location ~ ^/api/v1/payments/(success|fail|cancel)/batch$",
  "location ^~ /api/v1/payments/checkout/",
  "location ^~ /api/v1/tickets/",
  "location ~ ^/api/v1/reservations/[^/]+/hold$",
  "location ~ ^/api/v1/reservations/hold(?:/batch)?$",
  "location ^~ /api/v1/admin/reports/ops",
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
  "nginx.cutover.conf.template",
  "REPORTING_INTERNAL_API_TOKEN",
  "envsubst",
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
