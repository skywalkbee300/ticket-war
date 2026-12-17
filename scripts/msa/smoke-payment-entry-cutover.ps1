param(
  [string]$PaymentBaseUrl = "http://127.0.0.1:18083",
  [string]$PaymentDbContainer = "ticket-war-payment-db",
  [string]$ReservationDbContainer = "ticket-war-reservation-db",
  [string]$RedisContainer = "ticket-war-redis",
  [string]$PaymentDbName = "ticket_payment",
  [string]$PaymentDbUser = "ticket_payment_user",
  [string]$ReservationDbName = "ticket_reservation",
  [string]$ReservationDbUser = "ticket_reservation_user",
  [string]$GatewayServiceToken = $env:PAYMENT_INTERNAL_API_TOKEN,
  [long]$UserId = 1
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($GatewayServiceToken)) {
  throw "GatewayServiceToken is required. Set PAYMENT_INTERNAL_API_TOKEN or pass -GatewayServiceToken."
}

function Invoke-ContainerPsql {
  param(
    [Parameter(Mandatory = $true)][string]$Container,
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$Username,
    [Parameter(Mandatory = $true)][string]$Sql
  )

  return & docker exec $Container psql -q -t -A -U $Username -d $Database -c $Sql
}

$seatLine =
  Invoke-ContainerPsql `
    -Container $ReservationDbContainer `
    -Database $ReservationDbName `
    -Username $ReservationDbUser `
    -Sql @"
SELECT c.game_id || '|' || c.seat_id || '|' || c.price
FROM reservation_seat_catalog c
JOIN reservation_seat_inventory i ON i.seat_id = c.seat_id
JOIN reservation_seat_identity si ON si.seat_id = c.seat_id
WHERE c.status = 'AVAILABLE' AND i.status = 'AVAILABLE'
AND NOT EXISTS (
  SELECT 1 FROM reservation_season_seats ss WHERE ss.home_team = si.home_team
    AND ss.season_year = si.season_year AND ss.stadium_name = si.stadium_name
    AND ss.section = si.section AND ss.row_label = si.row_label AND ss.seat_number = si.seat_number
)
ORDER BY c.seat_id
LIMIT 1;
"@ |
  Select-Object -First 1

if ([string]::IsNullOrWhiteSpace($seatLine)) {
  throw "No AVAILABLE seat exists in the isolated reservation database. Run the isolated DB backfill first."
}

$parts = $seatLine.Trim().Split('|')
if ($parts.Count -ne 3) {
  throw "Unable to parse isolated reservation seat: $seatLine"
}

$gameId = [long]$parts[0]
$seatId = [long]$parts[1]
$amount = [int]$parts[2]
$idempotencyKey = "msa-payment-entry-smoke-" + [Guid]::NewGuid().ToString("N")
$reservationId = $null

$headers = @{
  "Content-Type" = "application/json"
  "X-Gateway-Service-Token" = $GatewayServiceToken
  "X-Authenticated-User-Id" = $UserId.ToString()
  "X-Authenticated-User-Role" = "USER"
  "X-Authenticated-Game-Id" = $gameId.ToString()
  "X-Trace-Id" = "msa-payment-entry-smoke"
}
$body = @{
  gameId = $gameId
  seatId = $seatId
  amount = $amount
  idempotencyKey = $idempotencyKey
  ticketType = "ADULT"
  deliveryMethod = "MOBILE_QR"
} | ConvertTo-Json -Compress

try {
  $response = Invoke-RestMethod -Method Post -Uri "$PaymentBaseUrl/api/v1/payments/entry" -Headers $headers -Body $body
  if ($null -eq $response.paymentRequestId -or $null -eq $response.reservationId) {
    throw "Unexpected payment entry response: $($response | ConvertTo-Json -Compress)"
  }
  $reservationId = [long]$response.reservationId
  Write-Host "Payment entry cutover smoke passed: paymentRequestId=$($response.paymentRequestId), reservationId=$reservationId" -ForegroundColor Green
} finally {
  $storedReservationId =
    Invoke-ContainerPsql `
      -Container $PaymentDbContainer `
      -Database $PaymentDbName `
      -Username $PaymentDbUser `
      -Sql "SELECT reservation_id FROM payments WHERE idempotency_key = '$idempotencyKey';" |
    Select-Object -First 1
  if (-not [string]::IsNullOrWhiteSpace($storedReservationId)) {
    $reservationId = [long]$storedReservationId.Trim()
    Invoke-ContainerPsql `
      -Container $PaymentDbContainer `
      -Database $PaymentDbName `
      -Username $PaymentDbUser `
      -Sql "DELETE FROM payments WHERE idempotency_key = '$idempotencyKey';" | Out-Null
  }
  if ($null -ne $reservationId) {
    Invoke-ContainerPsql `
      -Container $ReservationDbContainer `
      -Database $ReservationDbName `
      -Username $ReservationDbUser `
      -Sql "DELETE FROM reservations WHERE id = $reservationId;" | Out-Null
    Invoke-ContainerPsql `
      -Container $ReservationDbContainer `
      -Database $ReservationDbName `
      -Username $ReservationDbUser `
      -Sql "UPDATE reservation_seat_catalog SET status = 'AVAILABLE', updated_at = NOW() WHERE seat_id = $seatId; UPDATE reservation_seat_inventory SET status = 'AVAILABLE', updated_at = NOW() WHERE seat_id = $seatId;" | Out-Null
  }
  & docker exec $RedisContainer redis-cli DEL "reservation:hold:seat:$seatId" | Out-Null
}
