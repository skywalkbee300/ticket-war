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

function Assert-NoTicketServiceCrossDomainForUpdate {
  $path = "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/repository/JdbcTicketCommandStore.java"
  $resolved = Resolve-RepoPath $path
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing text file: $path"
    return
  }

  $content = Get-Content -Raw -Path $resolved
  if ($content -match "FOR UPDATE(?! OF t)") {
    Add-Failure "$path must only use ticket-row locks via 'FOR UPDATE OF t'"
  }
}

Write-Host "MSA service ownership cutover check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "docs/msa-service-ownership-cutover-v2.md"

Assert-TextContains "docs/msa-service-ownership-cutover-v2.md" @(
  "Ticket Runtime Ownership",
  "PaymentTicketRuntimeAdapter",
  "cancelByPaymentRequestId",
  "TICKET_NOT_ISSUED",
  "MSA_TICKET_ENABLED"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/payment/PaymentTicketRuntimeAdapter.java" @(
  "msaRuntimeProperties.isTicketEnabled()",
  "externalTicketServiceClient.issue",
  "externalTicketServiceClient.cancelByPaymentRequestId",
  "payment.getPaymentRequestId()",
  "requireAccepted",
  "TICKET_NOT_ISSUED"
)
Assert-TextNotContains "backend/src/main/java/com/ticketwar/backend/integration/payment/PaymentTicketRuntimeAdapter.java" @(
  "TicketRepository",
  "findByPaymentId"
)

Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/ticketservice/ExternalTicketServiceClient.java" @(
  "cancelByPaymentRequestId",
  "/internal/tickets/by-payment/{paymentRequestId}/cancel"
)

Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/controller/InternalTicketController.java" @(
  '@PostMapping("/by-payment/{paymentRequestId}/cancel")',
  "cancelByPaymentRequestId"
)

Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/service/TicketOperationService.java" @(
  "cancelByPaymentRequestId",
  "findByPaymentRequestIdForUpdate",
  "TICKET_NOT_ISSUED",
  "cancelTicket(ticket, request, traceId, paymentRequestId.trim())"
)

Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/repository/JdbcTicketCommandStore.java" @(
  "FOR UPDATE OF t"
)
Assert-NoTicketServiceCrossDomainForUpdate

Assert-TextContains "ticket-service/src/test/java/com/ticketwar/ticketservice/ticket/service/TicketOperationServiceTest.java" @(
  "cancelByPaymentRequestId_shouldCancelIssuedTicketAndPublishEvent",
  "paymentRequestId",
  "pay_1",
  "cancelByPaymentRequestId_shouldReturnNoopWhenTicketIsNotIssuedYet"
)

Assert-TextContains "backend/src/test/java/com/ticketwar/backend/integration/payment/PaymentTicketRuntimeAdapterTest.java" @(
  "cancelIssuedTicketByPayment_shouldAllowNotIssuedNoopWhenTicketMsaEnabled",
  "cancelIssuedTicketByPayment_shouldThrowWhenTicketServiceRejectsCancel",
  "ALREADY_CHECKED_IN"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA service ownership cutover check failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA service ownership cutover check passed." -ForegroundColor Green
