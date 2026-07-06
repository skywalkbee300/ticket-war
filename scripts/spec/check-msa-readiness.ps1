param(
  [string]$ReadinessDocPath = "docs/msa-readiness-v1.md",
  [string]$EventContractPath = "docs/msa-event-contracts-v1.json"
)

$ErrorActionPreference = "Stop"

function Resolve-RepoPath {
  param([string]$Path)
  return Join-Path (Get-Location) $Path
}

$failures = New-Object System.Collections.Generic.List[string]

$readinessPath = Resolve-RepoPath $ReadinessDocPath
$contractPath = Resolve-RepoPath $EventContractPath

if (-not (Test-Path $readinessPath)) {
  $failures.Add("MSA readiness document not found: $ReadinessDocPath")
}
if (-not (Test-Path $contractPath)) {
  $failures.Add("MSA event contract file not found: $EventContractPath")
}

if ($failures.Count -gt 0) {
  foreach ($failure in $failures) { Write-Host " - $failure" -ForegroundColor Red }
  exit 1
}

$doc = Get-Content -Raw -Path $readinessPath
$contract = Get-Content -Raw -Path $contractPath | ConvertFrom-Json

$requiredDomains = @(
  "Reservation",
  "Payment",
  "Ticket",
  "Notification",
  "Pricing",
  "Membership",
  "Reporting"
)

foreach ($domain in $requiredDomains) {
  if ($doc -notmatch [regex]::Escape($domain)) {
    $failures.Add("Readiness document does not mention required domain: $domain")
  }
}

$requiredEventTypes = @(
  "payment.succeeded.v1",
  "payment.failed.v1",
  "reservation.confirmed.v1",
  "reservation.cancelled.v1",
  "reservation.failed.v1",
  "reservation.expired.v1",
  "ticket.issued.v1",
  "ticket.cancelled.v1",
  "payment.refund.completed.v1",
  "game.changed.v1",
  "resale.offer.issued.v1",
  "notification.send.requested.v1"
)

$eventTypes = @($contract.events | ForEach-Object { $_.eventType })
$duplicateEventTypes = $eventTypes | Group-Object | Where-Object { $_.Count -gt 1 } | ForEach-Object { $_.Name }
foreach ($duplicateEventType in $duplicateEventTypes) {
  $failures.Add("Duplicate event contract found: $duplicateEventType")
}

foreach ($eventType in $requiredEventTypes) {
  if ($eventTypes -notcontains $eventType) {
    $failures.Add("Event contract missing required event: $eventType")
  }
  if ($doc -notmatch [regex]::Escape($eventType)) {
    $failures.Add("Readiness document does not mention required event: $eventType")
  }
}

$requiredEnvelopeFields = @(
  "eventId",
  "eventType",
  "eventVersion",
  "occurredAt",
  "producer",
  "aggregateType",
  "aggregateId",
  "dedupeKey",
  "traceId",
  "payload"
)
$envelopeFields = @($contract.commonEnvelope)
foreach ($field in $requiredEnvelopeFields) {
  if ($envelopeFields -notcontains $field) {
    $failures.Add("Common event envelope missing field: $field")
  }
}

foreach ($event in $contract.events) {
  if ([string]::IsNullOrWhiteSpace($event.eventType)) {
    $failures.Add("Event has blank eventType")
  }
  if ($event.eventVersion -ne 1) {
    $failures.Add("$($event.eventType) must start with eventVersion 1")
  }
  if ($event.eventType -notmatch ("\.v" + $event.eventVersion + "$")) {
    $failures.Add("$($event.eventType) suffix must match eventVersion $($event.eventVersion)")
  }
  if ([string]::IsNullOrWhiteSpace($event.producer)) {
    $failures.Add("$($event.eventType) has blank producer")
  }
  if ([string]::IsNullOrWhiteSpace($event.aggregateType)) {
    $failures.Add("$($event.eventType) has blank aggregateType")
  }
  if ([string]::IsNullOrWhiteSpace($event.dedupeKeyPattern)) {
    $failures.Add("$($event.eventType) has blank dedupeKeyPattern")
  }
  if ($event.dedupeKeyPattern -notmatch "\{.+\}") {
    $failures.Add("$($event.eventType) dedupeKeyPattern must include at least one placeholder")
  }
  if (@($event.consumers).Count -eq 0) {
    $failures.Add("$($event.eventType) must define at least one consumer")
  }
  if (@($event.requiredPayloadFields).Count -eq 0) {
    $failures.Add("$($event.eventType) must define requiredPayloadFields")
  }
}

$requiredPriorityMarkers = @(
  "1순위: Notification",
  "2순위: Payment",
  "3순위: Ticket",
  "4순위: Reporting"
)
foreach ($marker in $requiredPriorityMarkers) {
  if ($doc -notmatch [regex]::Escape($marker)) {
    $failures.Add("Readiness document missing split priority marker: $marker")
  }
}

$requiredOutboxTerms = @(
  "domain_event_outbox",
  "PENDING",
  "PUBLISHING",
  "PUBLISHED",
  "FAILED",
  "DEAD_LETTER"
)
foreach ($term in $requiredOutboxTerms) {
  if ($doc -notmatch [regex]::Escape($term)) {
    $failures.Add("Readiness document missing Outbox term: $term")
  }
}

if ($failures.Count -gt 0) {
  Write-Host "MSA readiness check failed:" -ForegroundColor Red
  foreach ($failure in $failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host "MSA readiness check passed: $($contract.events.Count) event contracts, $($requiredDomains.Count) domains" -ForegroundColor Green
