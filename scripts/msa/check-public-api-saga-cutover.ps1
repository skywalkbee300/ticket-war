param()

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$Failures = New-Object System.Collections.Generic.List[string]

function Assert-TextContains {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string[]]$Terms
  )

  $resolved = Join-Path $RepoRoot $Path
  if (-not (Test-Path $resolved)) {
    $Failures.Add("Missing required file: $Path")
    return
  }
  $content = Get-Content -Raw -Path $resolved
  foreach ($term in $Terms) {
    if ($content -notmatch [regex]::Escape($term)) {
      $Failures.Add("$Path must contain '$term'")
    }
  }
}

Write-Host "MSA Public API/Saga cutover contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-TextContains "gateway/nginx.cutover.conf.template" @(
  "/api/v1/payments/[^/]+/receipt",
  "/api/v1/admin/msa/sagas",
  "/api/v1/payments/entry(?:/batch)?",
  "location = /api/v1/payments/webhook",
  "X-MSA-Route-Owner ticket-service",
  "proxy_pass http://ticket_upstream",
  "location ~ ^/api/v1/reservations/hold(?:/batch)?$",
  "X-MSA-Route-Owner reservation-service",
  "X-Gateway-Service-Token"
)
Assert-TextContains "payment-service/src/main/resources/application.yml" @(
  "PAYMENT_SAGA_CONSUMER_ENABLED:false",
  "reservation.events.v1,ticket.events.v1",
  "MSA_KAFKA_DLT_ENABLED:false",
  ".dead-letter.v1"
)
Assert-TextContains "backend/src/main/resources/application-local.yml" @(
  "PAYMENT_SAGA_CONSUMER_GROUP_ID:payment-saga-service"
)
Assert-TextContains "backend/src/main/resources/application-prod.yml" @(
  "PAYMENT_SAGA_CONSUMER_GROUP_ID:payment-saga-service"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/msa/ops/MsaKafkaOpsProperties.java" @(
  "payment-saga-service"
)
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/msa/kafka/KafkaDeadLetterConfig.java" @(
  "DeadLetterPublishingRecoverer",
  "DefaultErrorHandler",
  "FixedBackOff"
)
Assert-TextContains "payment-service/src/main/resources/db/migration/V2__create_payment_saga_operations.sql" @(
  "payment_sagas",
  "payment_saga_events",
  "MANUAL_REQUIRED"
)
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/saga/JdbcPaymentSagaStore.java" @(
  "ON CONFLICT (event_id) DO UPDATE",
  "payment_saga_events.status = 'FAILED'",
  "last_event_payload = COALESCE(:payload, last_event_payload)"
)
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/saga/KafkaPaymentSagaEventConsumer.java" @(
  "reservation.confirmed.v1",
  "ticket.issued.v1",
  "claimEvent",
  "markEventFailed"
)
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/saga/PaymentSagaCoordinator.java" @(
  "markWaitingTicket",
  "markCompleted",
  "markCompensating",
  "markManualRequired"
)
Assert-TextContains "docs/msa-public-api-saga-cutover-v1.md" @(
  "직접 라우팅",
  "BFF fallback",
  "POST /api/v1/payments/entry",
  "POST /api/v1/reservations/hold",
  "GET /api/v1/tickets",
  "PAYMENT_SAGA_CONSUMER_ENABLED=true",
  "MANUAL_REQUIRED"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA Public API/Saga cutover contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host "MSA Public API/Saga cutover contract passed" -ForegroundColor Green
