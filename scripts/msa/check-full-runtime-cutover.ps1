param()

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$Failures = New-Object System.Collections.Generic.List[string]

function Assert-TextContains {
  param([string]$Path, [string[]]$Terms)
  $resolved = Join-Path $RepoRoot $Path
  if (-not (Test-Path $resolved)) {
    $Failures.Add("Missing required file: $Path")
    return
  }
  $content = Get-Content -Raw $resolved
  foreach ($term in $Terms) {
    if ($content -notmatch [regex]::Escape($term)) {
      $Failures.Add("$Path must contain '$term'")
    }
  }
}

function Assert-TextNotContains {
  param([string]$Path, [string[]]$Terms)
  $resolved = Join-Path $RepoRoot $Path
  if (-not (Test-Path $resolved)) {
    $Failures.Add("Missing required file: $Path")
    return
  }
  $content = Get-Content -Raw $resolved
  foreach ($term in $Terms) {
    if ($content -match [regex]::Escape($term)) {
      $Failures.Add("$Path must not contain '$term'")
    }
  }
}

function Assert-TextOccurrenceCount {
  param([string]$Path, [string]$Term, [int]$ExpectedCount)
  $resolved = Join-Path $RepoRoot $Path
  if (-not (Test-Path $resolved)) {
    $Failures.Add("Missing required file: $Path")
    return
  }
  $content = Get-Content -Raw $resolved
  $actualCount = ([regex]::Matches($content, [regex]::Escape($Term))).Count
  if ($actualCount -ne $ExpectedCount) {
    $Failures.Add("$Path must contain '$Term' exactly $ExpectedCount time(s), found $actualCount")
  }
}

Write-Host "MSA full runtime cutover contract check" -ForegroundColor Cyan
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/payment/controller/PublicPaymentController.java" @(
  'PostMapping("/entry")',
  'PostMapping("/entry/batch")',
  "succeedForUser",
  "failForUser",
  "cancelForUser",
  "requireSandboxActions",
  "prepareCheckout",
  "completeCheckout",
  "refundablePayments"
)
Assert-TextContains "gateway/nginx.cutover.conf.template" @(
  "/api/v1/payments/entry(?:/batch)?",
  "/api/v1/payments/[^/]+/(success|fail|cancel)",
  "/api/v1/payments/(success|fail|cancel)/batch",
  "/api/v1/payments/checkout/",
  "/api/v1/payments/refundable",
  "location = /api/v1/payments/webhook",
  "X-MSA-Route-Owner payment-service",
  "proxy_pass http://payment_upstream"
)
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/payment/entry/PaymentEntryService.java" @(
  "lockIdempotencyKey",
  "prepareBatch",
  "releasePrepared"
)
Assert-TextContains "reservation-service/src/main/java/com/ticketwar/reservationservice/reservation/controller/InternalReservationController.java" @(
  "/payment-entry/prepare",
  "/payment-entry/prepare/batch",
  "/payment-entry/release"
)
Assert-TextContains "reservation-service/src/main/java/com/ticketwar/reservationservice/reservation/service/PaymentEntryReservationService.java" @(
  "ReservationHoldService",
  "findGamePaymentPolicy",
  "releaseHoldForUser"
)
Assert-TextContains "reservation-service/src/main/resources/db/migration/V4__add_game_payment_policy_snapshot.sql" @(
  "reservation_game_payment_policies",
  "cancellation_deadline_minutes_before_game"
)
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/payment/entry/PaymentEntryReservationClient.java" @(
  "/internal/reservations/payment-entry",
  "/prepare/batch"
)
Assert-TextContains "scripts/msa/smoke-payment-entry-cutover.ps1" @(
  "Payment entry cutover smoke passed",
  "reservation_seat_catalog",
  "X-Gateway-Service-Token",
  "reservation:hold:seat"
)
Assert-TextNotContains "gateway/nginx.cutover.conf.template" @(
  "location ^~ /api/v1/reservations/ {"
)
Assert-TextContains "reservation-service/src/main/java/com/ticketwar/reservationservice/reservation/controller/PublicReservationController.java" @(
  "releaseHoldForUser",
  "GatewayIdentityFilter.USER_ID_ATTRIBUTE"
)
Assert-TextContains "gateway/nginx.cutover.conf.template" @(
  "location ~ ^/api/v1/reservations/[^/]+/hold$",
  "X-MSA-Route-Owner reservation-service",
  "location ~ ^/api/v1/reservations/hold(?:/batch)?$",
  "/_gateway/auth/reservation-access"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/global/security/GatewayReservationAccessController.java" @(
  "verifyActiveSession",
  "X-Authenticated-Game-Id"
)
Assert-TextContains "payment-service/src/main/resources/application.yml" @(
  "PAYMENT_PUBLIC_SANDBOX_ACTIONS_ENABLED:false",
  "PAYMENT_SAGA_WATCHDOG_ENABLED:false"
)
Assert-TextContains "payment-service/src/main/java/com/ticketwar/paymentservice/saga/PaymentSagaWatchdog.java" @(
  "findStaleActive",
  "markManualRequired",
  "saga-watchdog"
)
Assert-TextContains "payment-service/src/main/resources/db/migration/V4__add_refund_policy_snapshot.sql" @(
  "refundable_until",
  "settlement_closed"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/payment/service/PaymentService.java" @(
  "syncExternalPaymentSnapshotWhenEnabled",
  "resolveRefundableUntil",
  "isSettlementClosed"
)
Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/controller/PublicTicketController.java" @(
  "getMyTickets",
  "getMyTicket",
  "giftTicket",
  "acceptGift",
  "declineGift",
  "revokeGift",
  "GatewayIdentityFilter.USER_ID_ATTRIBUTE"
)
Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/repository/JdbcTicketCommandStore.java" @(
  "findByOwnerUserId",
  "enrichTicketProjection",
  "COALESCE(:stadiumName, stadium_name)"
)
Assert-TextContains "gateway/nginx.cutover.conf.template" @(
  "location = /api/v1/tickets",
  "X-MSA-Route-Owner ticket-service",
  "proxy_pass http://ticket_upstream"
)
Assert-TextNotContains "backend/src/main/java/com/ticketwar/backend/groupbooking/service/GroupBookingService.java" @(
  "TicketService"
)
Assert-TextOccurrenceCount `
  "backend/src/main/java/com/ticketwar/backend/integration/payment/PaymentTicketRuntimeAdapter.java" `
  "localAdapter.issueForPaymentSuccess(payment)" `
  1
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/ticket/service/TicketGiftExpireScheduler.java" @(
  "isTicketEnabled"
)
Assert-TextOccurrenceCount `
  "backend/src/main/java/com/ticketwar/backend/integration/payment/PaymentTicketRuntimeAdapter.java" `
  "localAdapter.cancelIssuedTicketByPayment(payment, reason, actorType, actorId)" `
  1
Assert-TextContains "ticket-service/src/main/resources/application.yml" @(
  "TICKET_QR_SECRET:change-this-ticket-qr-secret"
)
Assert-TextContains "ticket-service/src/main/resources/db/migration/V3__add_ticket_gift_ownership.sql" @(
  "CREATE TABLE IF NOT EXISTS ticket_gifts",
  "idx_ticket_gifts_pending_expiry"
)
Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/service/PublicTicketGiftService.java" @(
  "transferOwnership",
  "ticket.gift.requested.v1",
  "ticket.gift.accepted.v1",
  "expireGiftRequests"
)
Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/service/TicketOperationService.java" @(
  "verifyAndCheckIn",
  "decodeAndValidate",
  "MessageDigest.isEqual",
  "TICKET_CHECKED_IN"
)
Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/controller/InternalTicketController.java" @(
  'PostMapping("/verify")',
  "TicketQrCheckInResponseDto",
  "TICKET_CANCELLED",
  "TICKET_ALREADY_CHECKED_IN"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/ticketservice/TicketCheckInRuntimeAdapter.java" @(
  "isTicketEnabled",
  "externalTicketServiceClient.verifyAndCheckIn",
  "mapErrorCode"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/specialbooking/service/SpecialBookingService.java" @(
  "PaymentTicketPort",
  "paymentTicketPort.issueForPaymentSuccess",
  "paymentTicketPort.cancelIssuedTicketByPayment"
)
Assert-TextNotContains "backend/src/main/java/com/ticketwar/backend/specialbooking/service/SpecialBookingService.java" @(
  "TicketService"
)
Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/controller/InternalTicketController.java" @(
  'GetMapping("/by-owner/{userId}")',
  "getOwnedTickets"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/ticketservice/SeasonPassTicketProjectionRuntimeAdapter.java" @(
  "isTicketEnabled",
  "getTicketsByOwner",
  "SEASON_TICKET"
)
Assert-TextNotContains "backend/src/main/java/com/ticketwar/backend/membership/service/SeasonPassPortalService.java" @(
  "TicketRepository"
)
Assert-TextContains "ticket-service/src/main/java/com/ticketwar/ticketservice/ticket/controller/InternalTicketController.java" @(
  'PostMapping("/by-reservations")',
  "getTicketProjectionsByReservationIds"
)
Assert-TextContains "backend/src/main/java/com/ticketwar/backend/integration/ticketservice/TicketHistoryProjectionRuntimeAdapter.java" @(
  "isTicketEnabled",
  "getTicketsByReservationIds"
)
Assert-TextNotContains "backend/src/main/java/com/ticketwar/backend/booking/service/BookingHistoryService.java" @(
  "TicketRepository"
)
Assert-TextNotContains "backend/src/main/java/com/ticketwar/backend/specialbooking/service/SpecialBookingService.java" @(
  "TicketRepository"
)
Assert-TextContains "notification-service/src/main/java/com/ticketwar/notificationservice/msa/kafka/KafkaNotificationEventConsumer.java" @(
  "ticket.gift.requested.v1",
  "ticket.gift.accepted.v1",
  "ticket.gift.expired.v1"
)
Assert-TextContains "docker-compose.gateway-cutover.yml" @(
  "PAYMENT_CHECKOUT_TOKEN_SECRET is required for gateway cutover"
)
Assert-TextContains "docs/msa-full-runtime-cutover-v1.md" @(
  "Payment 단계",
  "Ticket 단계",
  "Rollback"
)

if ($Failures.Count -gt 0) {
  Write-Host "MSA full runtime cutover contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) { Write-Host " - $failure" -ForegroundColor Red }
  exit 1
}
Write-Host "MSA full runtime cutover contract passed" -ForegroundColor Green
