param(
  [string]$SourceContainer = "ticket-war-postgres",
  [string]$SourceDatabase = $(if ($env:DB_NAME) { $env:DB_NAME } else { "ticket_war" }),
  [string]$SourceUsername = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "ticket_user" }),
  [switch]$RequireDomainData
)

$ErrorActionPreference = "Stop"

function Invoke-Count {
  param(
    [Parameter(Mandatory = $true)][string]$Container,
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$Username,
    [Parameter(Mandatory = $true)][string]$Query
  )
  $value = & docker exec $Container psql -v ON_ERROR_STOP=1 -At -U $Username -d $Database -c $Query
  if ($LASTEXITCODE -ne 0) {
    throw "Count query failed in $Container."
  }
  return [long]($value | Select-Object -Last 1)
}

function Assert-CountEqual {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][string]$TargetContainer,
    [Parameter(Mandatory = $true)][string]$TargetDatabase,
    [Parameter(Mandatory = $true)][string]$TargetUsername,
    [Parameter(Mandatory = $true)][string]$SourceQuery,
    [Parameter(Mandatory = $true)][string]$TargetQuery
  )
  $sourceCount = Invoke-Count $SourceContainer $SourceDatabase $SourceUsername $SourceQuery
  $targetCount = Invoke-Count $TargetContainer $TargetDatabase $TargetUsername $TargetQuery
  if ($sourceCount -ne $targetCount) {
    throw "$Name count mismatch: shared=$sourceCount isolated=$targetCount"
  }
  Write-Host "PASS $Name count=$sourceCount" -ForegroundColor Green
}

function Invoke-Scalar {
  param(
    [Parameter(Mandatory = $true)][string]$Container,
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$Username,
    [Parameter(Mandatory = $true)][string]$Query
  )
  $value = & docker exec $Container psql -v ON_ERROR_STOP=1 -At -U $Username -d $Database -c $Query
  if ($LASTEXITCODE -ne 0) {
    throw "Verification query failed in $Container."
  }
  return [string]($value | Select-Object -Last 1).Trim()
}

function Assert-ScalarEqual {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][string]$TargetContainer,
    [Parameter(Mandatory = $true)][string]$TargetDatabase,
    [Parameter(Mandatory = $true)][string]$TargetUsername,
    [Parameter(Mandatory = $true)][string]$SourceQuery,
    [Parameter(Mandatory = $true)][string]$TargetQuery
  )
  $sourceValue = Invoke-Scalar $SourceContainer $SourceDatabase $SourceUsername $SourceQuery
  $targetValue = Invoke-Scalar $TargetContainer $TargetDatabase $TargetUsername $TargetQuery
  if ($sourceValue -ne $targetValue) {
    throw "$Name value mismatch: shared=$sourceValue isolated=$targetValue"
  }
  Write-Host "PASS $Name value=$sourceValue" -ForegroundColor Green
}

function Assert-SourceZero {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][string]$Query
  )
  $value = Invoke-Count $SourceContainer $SourceDatabase $SourceUsername $Query
  if ($value -ne 0) {
    throw "$Name failed: count=$value"
  }
  Write-Host "PASS $Name count=0" -ForegroundColor Green
}

function Assert-SourcePopulated {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][string]$Table
  )
  $count = Invoke-Count $SourceContainer $SourceDatabase $SourceUsername "SELECT COUNT(*) FROM $Table"
  if ($count -le 0) {
    throw "$Name must contain at least one row for a populated cutover rehearsal."
  }
  Write-Host "PASS populated $Name count=$count" -ForegroundColor Green
}

Write-Host "MSA isolated database verification" -ForegroundColor Cyan

if ($RequireDomainData) {
  Assert-SourcePopulated "payments" "payments"
  Assert-SourcePopulated "reservations" "reservations"
  Assert-SourcePopulated "tickets" "tickets"
}

Assert-SourceZero "payment reservation references" `
  "SELECT COUNT(*) FROM payments p LEFT JOIN reservations r ON r.id = p.reservation_id WHERE r.id IS NULL"
Assert-SourceZero "ticket reservation references" `
  "SELECT COUNT(*) FROM tickets t LEFT JOIN reservations r ON r.id = t.reservation_id WHERE r.id IS NULL"
Assert-SourceZero "ticket payment references" `
  "SELECT COUNT(*) FROM tickets t LEFT JOIN payments p ON p.id = t.payment_id WHERE p.id IS NULL"
Assert-SourceZero "reservation seat references" `
  "SELECT COUNT(*) FROM reservations r LEFT JOIN seats s ON s.id = r.seat_id WHERE s.id IS NULL"

Assert-CountEqual "payments" "ticket-war-payment-db" `
  $(if ($env:PAYMENT_ISOLATED_DB_NAME) { $env:PAYMENT_ISOLATED_DB_NAME } else { "ticket_payment" }) `
  $(if ($env:PAYMENT_ISOLATED_DB_USERNAME) { $env:PAYMENT_ISOLATED_DB_USERNAME } else { "ticket_payment_user" }) `
  "SELECT COUNT(*) FROM payments" "SELECT COUNT(*) FROM payments"

Assert-CountEqual "reservations" "ticket-war-reservation-db" `
  $(if ($env:RESERVATION_ISOLATED_DB_NAME) { $env:RESERVATION_ISOLATED_DB_NAME } else { "ticket_reservation" }) `
  $(if ($env:RESERVATION_ISOLATED_DB_USERNAME) { $env:RESERVATION_ISOLATED_DB_USERNAME } else { "ticket_reservation_user" }) `
  "SELECT COUNT(*) FROM reservations" "SELECT COUNT(*) FROM reservations"

Assert-CountEqual "tickets" "ticket-war-ticket-db" `
  $(if ($env:TICKET_ISOLATED_DB_NAME) { $env:TICKET_ISOLATED_DB_NAME } else { "ticket_ticket" }) `
  $(if ($env:TICKET_ISOLATED_DB_USERNAME) { $env:TICKET_ISOLATED_DB_USERNAME } else { "ticket_ticket_user" }) `
  "SELECT COUNT(*) FROM tickets" "SELECT COUNT(*) FROM tickets"

Assert-CountEqual "notification contacts" "ticket-war-notification-db" `
  $(if ($env:NOTIFICATION_ISOLATED_DB_NAME) { $env:NOTIFICATION_ISOLATED_DB_NAME } else { "ticket_notification" }) `
  $(if ($env:NOTIFICATION_ISOLATED_DB_USERNAME) { $env:NOTIFICATION_ISOLATED_DB_USERNAME } else { "ticket_notification_user" }) `
  "SELECT COUNT(*) FROM users" "SELECT COUNT(*) FROM notification_user_contacts"

Assert-CountEqual "reporting games" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT COUNT(*) FROM games" "SELECT COUNT(*) FROM reporting_games"

Assert-CountEqual "reporting seats" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT COUNT(*) FROM seats" "SELECT COUNT(*) FROM reporting_seats"

Assert-CountEqual "reporting payments" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT COUNT(*) FROM payments" "SELECT COUNT(*) FROM reporting_payments"

Assert-CountEqual "reporting tickets" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT COUNT(*) FROM tickets" "SELECT COUNT(*) FROM reporting_tickets"

Assert-ScalarEqual "payments digest" "ticket-war-payment-db" `
  $(if ($env:PAYMENT_ISOLATED_DB_NAME) { $env:PAYMENT_ISOLATED_DB_NAME } else { "ticket_payment" }) `
  $(if ($env:PAYMENT_ISOLATED_DB_USERNAME) { $env:PAYMENT_ISOLATED_DB_USERNAME } else { "ticket_payment_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', payment_request_id, reservation_id, amount, status, COALESCE(provider_transaction_id, ''), payment_method_type, booking_channel), ',' ORDER BY payment_request_id), '')) FROM payments" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', payment_request_id, reservation_id, amount, status, COALESCE(provider_transaction_id, ''), payment_method_type, booking_channel), ',' ORDER BY payment_request_id), '')) FROM payments"

Assert-ScalarEqual "reservations digest" "ticket-war-reservation-db" `
  $(if ($env:RESERVATION_ISOLATED_DB_NAME) { $env:RESERVATION_ISOLATED_DB_NAME } else { "ticket_reservation" }) `
  $(if ($env:RESERVATION_ISOLATED_DB_USERNAME) { $env:RESERVATION_ISOLATED_DB_USERNAME } else { "ticket_reservation_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', id, user_id, game_id, seat_id, status, booking_channel, booking_audience_type), ',' ORDER BY id), '')) FROM reservations" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', id, user_id, game_id, seat_id, status, booking_channel, booking_audience_type), ',' ORDER BY id), '')) FROM reservations"

Assert-ScalarEqual "tickets digest" "ticket-war-ticket-db" `
  $(if ($env:TICKET_ISOLATED_DB_NAME) { $env:TICKET_ISOLATED_DB_NAME } else { "ticket_ticket" }) `
  $(if ($env:TICKET_ISOLATED_DB_USERNAME) { $env:TICKET_ISOLATED_DB_USERNAME } else { "ticket_ticket_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', ticket_number, reservation_id, payment_request_id, status, user_id, COALESCE(owner_user_id, user_id), game_id, seat_id, delivery_method), ',' ORDER BY ticket_number), '')) FROM tickets" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', ticket_number, reservation_id, payment_request_id, status, user_id, COALESCE(owner_user_id, user_id), game_id, seat_id, delivery_method), ',' ORDER BY ticket_number), '')) FROM tickets"

Assert-ScalarEqual "notification contacts digest" "ticket-war-notification-db" `
  $(if ($env:NOTIFICATION_ISOLATED_DB_NAME) { $env:NOTIFICATION_ISOLATED_DB_NAME } else { "ticket_notification" }) `
  $(if ($env:NOTIFICATION_ISOLATED_DB_USERNAME) { $env:NOTIFICATION_ISOLATED_DB_USERNAME } else { "ticket_notification_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', id, email, COALESCE(phone_number, '')), ',' ORDER BY id), '')) FROM users" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', id, email, COALESCE(phone_number, '')), ',' ORDER BY id), '')) FROM notification_user_contacts"

Assert-ScalarEqual "reporting games digest" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', id, home_team, away_team, stadium_name, extract(epoch from starts_at), status), ',' ORDER BY id), '')) FROM games" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', game_id, home_team, away_team, stadium_name, extract(epoch from starts_at), status), ',' ORDER BY game_id), '')) FROM reporting_games"

Assert-ScalarEqual "notification preferences digest" "ticket-war-notification-db" `
  $(if ($env:NOTIFICATION_ISOLATED_DB_NAME) { $env:NOTIFICATION_ISOLATED_DB_NAME } else { "ticket_notification" }) `
  $(if ($env:NOTIFICATION_ISOLATED_DB_USERNAME) { $env:NOTIFICATION_ISOLATED_DB_USERNAME } else { "ticket_notification_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', user_id, email_enabled, sms_enabled, COALESCE(phone_number, ''), payment_notifications_enabled, refund_notifications_enabled, resale_offer_notifications_enabled, game_change_notifications_enabled, inquiry_notifications_enabled), ',' ORDER BY user_id), '')) FROM notification_preferences" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', user_id, email_enabled, sms_enabled, COALESCE(phone_number, ''), payment_notifications_enabled, refund_notifications_enabled, resale_offer_notifications_enabled, game_change_notifications_enabled, inquiry_notifications_enabled), ',' ORDER BY user_id), '')) FROM notification_preferences"

Assert-ScalarEqual "reporting seats digest" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', id, game_id, grade, status), ',' ORDER BY id), '')) FROM seats" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', seat_id, game_id, seat_grade, status), ',' ORDER BY seat_id), '')) FROM reporting_seats"

Assert-ScalarEqual "reporting payments digest" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', p.payment_request_id, p.status, p.amount, COALESCE(p.payment_method_type, 'UNKNOWN'), COALESCE(p.booking_channel, r.booking_channel, 'ONLINE'), r.game_id, r.seat_id, s.grade), ',' ORDER BY p.payment_request_id), '')) FROM payments p JOIN reservations r ON r.id = p.reservation_id JOIN seats s ON s.id = r.seat_id" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', payment_request_id, status, amount, payment_method_type, booking_channel, game_id, seat_id, seat_grade), ',' ORDER BY payment_request_id), '')) FROM reporting_payments"

Assert-ScalarEqual "reporting tickets digest" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', ticket_number, status, game_id, seat_id, COALESCE(owner_user_id, user_id), delivery_method), ',' ORDER BY ticket_number), '')) FROM tickets" `
  "SELECT md5(COALESCE(string_agg(concat_ws('|', ticket_number, status, game_id, seat_id, owner_user_id, delivery_method), ',' ORDER BY ticket_number), '')) FROM reporting_tickets"

Write-Host "MSA isolated database verification passed." -ForegroundColor Green
