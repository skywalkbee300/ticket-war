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
  "cancelForPaymentCancellation"
)

Assert-TextContains "reservation-service/src/main/java/com/ticketwar/reservationservice/reservation/dto/ReservationDomainEventPayload.java" @(
  "sourcePaymentRequestId"
)

Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/dto/TicketDomainEventPayload.java" @(
  "paymentRequestId"
)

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
