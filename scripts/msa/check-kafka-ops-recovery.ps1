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

$consumerServices = @(
  @{ Name = "reservation-service"; Package = "reservationservice"; Consumer = "KafkaReservationEventConsumer" },
  @{ Name = "ticket-service"; Package = "ticketservice"; Consumer = "KafkaTicketEventConsumer" },
  @{ Name = "notification-service"; Package = "notificationservice"; Consumer = "KafkaNotificationEventConsumer" },
  @{ Name = "reporting-service"; Package = "reportingservice"; Consumer = "KafkaReportingEventConsumer" }
)

$producerServices = @(
  @{ Name = "payment-service"; Package = "paymentservice" },
  @{ Name = "reservation-service"; Package = "reservationservice" },
  @{ Name = "ticket-service"; Package = "ticketservice" }
)

Write-Host "Kafka ops recovery contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "docs/msa-kafka-ops-recovery-v1.md"
Assert-PathExists "backend/src/main/resources/db/migration/V45__create_domain_event_failed_events.sql"
Assert-TextContains "backend/src/main/resources/db/migration/V45__create_domain_event_failed_events.sql" @(
  "domain_event_failed_events",
  "payload_json JSONB",
  "raw_message TEXT",
  "failure_count",
  "retry_count",
  "CHECK (status IN ('FAILED', 'REPROCESSING', 'RESOLVED'))",
  "CHECK (failure_count >= 1 AND retry_count >= 0)",
  "idx_domain_event_failed_events_consumer_status"
)
Assert-TextContains "docs/msa-db-ownership-map-v1.json" @("domain_event_failed_events")
Assert-TextContains "docs/msa-kafka-ops-recovery-v1.md" @(
  "DLQ",
  "domain_event_failed_events",
  "수동 재처리",
  "consumer lag",
  "ticketwar.msa.kafka.consumer.failed",
  "ticketwar.msa.kafka.outbox.lag.seconds",
  "Runbook"
)

foreach ($service in $consumerServices) {
  $base = "$($service.Name)/src/main/java/com/ticketwar/$($service.Package)/msa/kafka"
  Assert-PathExists "$base/KafkaFailedEventStore.java"
  Assert-PathExists "$base/KafkaFailedEventRetryService.java"
  Assert-PathExists "$base/KafkaFailedEventOperationsController.java"
  Assert-PathExists "$base/KafkaEventMetrics.java"
  Assert-TextContains "$base/$($service.Consumer).java" @(
    "KafkaFailedEventStore",
    "KafkaEventMetrics",
    "recordFailure",
    "recordConsumerProcessed",
    "recordConsumerDuplicate",
    "recordConsumerFailed",
    "recordConsumerFailedEvent",
    "recordUnparseableFailure",
    "resolveByEventId",
    "isProcessed"
  )
  Assert-TextContains "$base/KafkaFailedEventStore.java" @(
    "domain_event_failed_events",
    "ON CONFLICT (event_id, consumer_name)",
    "consumer_name = :consumerName",
    "INVALID_EVENT_TYPE",
    "normalizeRawMessage",
    "status = CASE",
    "status = 'REPROCESSING'",
    "expiredAt",
    "resolveByEventId",
    "markReprocessing",
    "markResolved",
    "markRetryFailed"
  )
  Assert-TextContains "$base/KafkaFailedEventOperationsController.java" @(
    "/internal/kafka/failed-events",
    "@GetMapping",
    "@PostMapping",
    "KafkaFailedEventStatus status",
    "ResponseEntity.notFound()",
    "/retry"
  )
  Assert-TextNotContains "$base/KafkaFailedEventStore.java" @(
    "truncate(rawMessage, 4000)"
  )
  Assert-TextContains "$base/KafkaEventMetrics.java" @(
    "ticketwar.msa.kafka.consumer.processed",
    "ticketwar.msa.kafka.consumer.failed",
    "ticketwar.msa.kafka.consumer.duplicate",
    "ticketwar.msa.kafka.consumer.failed_event.recorded",
    "ticketwar.msa.kafka.consumer.retry"
  )
}

foreach ($service in $producerServices) {
  $base = "$($service.Name)/src/main/java/com/ticketwar/$($service.Package)/msa/kafka"
  Assert-PathExists "$base/KafkaEventMetrics.java"
  Assert-TextContains "$base/KafkaDomainEventOutboxRelay.java" @(
    "KafkaEventMetrics",
    "startOutboxRelayTimer",
    "recordOutboxPublished",
    "recordOutboxFailed"
  )
  Assert-TextContains "$base/KafkaEventMetrics.java" @(
    "ticketwar.msa.kafka.outbox.published",
    "ticketwar.msa.kafka.outbox.failed",
    "ticketwar.msa.kafka.outbox.relay.duration",
    "ticketwar.msa.kafka.outbox.lag.seconds"
  )
}

Assert-TextContains "scripts/release-candidate/check-release-candidate.ps1" @(
  "docs/msa-kafka-ops-recovery-v1.md",
  "scripts/msa/check-kafka-ops-recovery.ps1",
  "Kafka ops recovery contract"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "Kafka ops recovery contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "Kafka ops recovery contract passed" -ForegroundColor Green
