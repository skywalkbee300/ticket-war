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

function Read-EventContracts {
  $path = Resolve-RepoPath "docs/msa-event-contracts-v1.json"
  if (-not (Test-Path $path)) {
    Add-Failure "Missing event contract file: docs/msa-event-contracts-v1.json"
    return @()
  }

  try {
    return @((Get-Content -Raw -Path $path | ConvertFrom-Json).events)
  } catch {
    Add-Failure "docs/msa-event-contracts-v1.json must be valid JSON: $($_.Exception.Message)"
    return @()
  }
}

function Find-EventContract {
  param(
    [Parameter(Mandatory = $true)][array]$Events,
    [Parameter(Mandatory = $true)][string]$EventType
  )

  return @($Events | Where-Object { $_.eventType -eq $EventType })[0]
}

function Assert-EventConsumers {
  param(
    [Parameter(Mandatory = $true)][array]$Events,
    [Parameter(Mandatory = $true)][string]$EventType,
    [Parameter(Mandatory = $true)][string[]]$Consumers
  )

  $event = Find-EventContract -Events $Events -EventType $EventType
  if ($null -eq $event) {
    Add-Failure "Missing event contract: $EventType"
    return
  }

  foreach ($consumer in $Consumers) {
    if (@($event.consumers) -notcontains $consumer) {
      Add-Failure "$EventType must include consumer '$consumer'"
    }
  }
}

function Assert-EventPayloadField {
  param(
    [Parameter(Mandatory = $true)][array]$Events,
    [Parameter(Mandatory = $true)][string]$EventType,
    [Parameter(Mandatory = $true)][string]$Field
  )

  $event = Find-EventContract -Events $Events -EventType $EventType
  if ($null -eq $event) {
    Add-Failure "Missing event contract: $EventType"
    return
  }

  if ((@($event.optionalPayloadFields) -notcontains $Field) -and
      (@($event.requiredPayloadFields) -notcontains $Field)) {
    Add-Failure "$EventType must define payload field '$Field'"
  }
}

Write-Host "MSA event/Saga transition contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "docs/msa-event-saga-transition-v1.md"
Assert-PathExists "docs/msa-event-contracts-v1.json"

Assert-TextContains "docs/msa-event-saga-transition-v1.md" @(
  "Saga orchestrator",
  "payment.succeeded.v1",
  "reservation.confirmed.v1",
  "ticket.issued.v1",
  "domain_event_consumer_inbox",
  "DEAD_LETTER",
  "보상 정책",
  "Fallback"
)

Assert-TextContains "docs/msa-event-contracts-v1.json" @(
  "reservation.confirmed.v1",
  "reservation.cancelled.v1",
  "reservation.failed.v1",
  "ticket.cancelled.v1",
  "sourcePaymentRequestId",
  "paymentRequestId"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/payment/event/service/PaymentDomainEventHandler.java" @(
  "CONSUMER_RESERVATION",
  "ReservationPaymentPort",
  "confirmForPaymentSuccess",
  "failForPaymentFailure",
  "cancelForPaymentCancellation",
  "noRollbackFor = RuntimeException.class",
  "processConsumer",
  "throwSagaFailureIfNeeded",
  "PaymentDomainEventSagaException"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/payment/event/service/PaymentDomainEventSagaException.java" @(
  "failedConsumers",
  "Payment domain event saga failed"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/msa/event/consumer/DomainEventConsumerInboxService.java" @(
  "noRollbackFor = RuntimeException.class",
  "markFailed"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/msa/event/consumer/DomainEventConsumerInboxAdminController.java" @(
  "/api/v1/admin/msa-events/inbox",
  "Role.AUDITOR",
  "Role.OPS_ADMIN"
)

Assert-TextContains "reservation-service/src/main/java/com/ticketwar/reservationservice/reservation/dto/ReservationDomainEventPayload.java" @(
  "sourcePaymentRequestId"
)

Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/dto/TicketDomainEventPayload.java" @(
  "paymentRequestId"
)

$events = Read-EventContracts
Assert-EventConsumers -Events $events -EventType "payment.succeeded.v1" -Consumers @("Reservation", "Notification")
Assert-EventConsumers -Events $events -EventType "payment.failed.v1" -Consumers @("Reservation", "Notification")
Assert-EventConsumers -Events $events -EventType "payment.refund.completed.v1" -Consumers @("Reservation", "Ticket", "Notification")
Assert-EventConsumers -Events $events -EventType "reservation.confirmed.v1" -Consumers @("Ticket", "Notification", "Reporting")
Assert-EventPayloadField -Events $events -EventType "reservation.confirmed.v1" -Field "sourcePaymentRequestId"
Assert-EventPayloadField -Events $events -EventType "reservation.confirmed.v1" -Field "sourcePaymentId"
Assert-EventPayloadField -Events $events -EventType "reservation.cancelled.v1" -Field "sourcePaymentRequestId"
Assert-EventPayloadField -Events $events -EventType "reservation.failed.v1" -Field "sourcePaymentRequestId"

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA event/Saga transition contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA event/Saga transition contract passed." -ForegroundColor Green
