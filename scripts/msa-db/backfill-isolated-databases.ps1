param(
  [string]$SourceHost = "postgres",
  [int]$SourcePort = 5432,
  [string]$SourceDatabase = $(if ($env:DB_NAME) { $env:DB_NAME } else { "ticket_war" }),
  [string]$SourceUsername = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "ticket_user" }),
  [string]$SourcePassword = $(if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "ticket_pass" })
)

$ErrorActionPreference = "Stop"

function Escape-SqlLiteral {
  param([Parameter(Mandatory = $true)][string]$Value)
  return $Value.Replace("'", "''")
}

function Assert-ContainerRunning {
  param([Parameter(Mandatory = $true)][string]$Container)
  $running = & docker inspect --format "{{.State.Running}}" $Container 2>$null
  if ($LASTEXITCODE -ne 0 -or $running -ne "true") {
    throw "Container '$Container' is not running. Start the isolated compose profile first."
  }
}

function Assert-IsolatedTargetClean {
  param(
    [Parameter(Mandatory = $true)][string]$Container,
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$Username,
    [Parameter(Mandatory = $true)][string[]]$SourceTables,
    [Parameter(Mandatory = $true)][string]$CheckBody
  )

  Assert-ContainerRunning $Container
  $sourceHostSql = Escape-SqlLiteral $SourceHost
  $sourceDatabaseSql = Escape-SqlLiteral $SourceDatabase
  $sourceUsernameSql = Escape-SqlLiteral $SourceUsername
  $sourcePasswordSql = Escape-SqlLiteral $SourcePassword
  $sourceTablesSql = $SourceTables -join ", "

  $sql = @"
BEGIN;
CREATE EXTENSION IF NOT EXISTS postgres_fdw;
DROP SCHEMA IF EXISTS backfill_source CASCADE;
DROP SERVER IF EXISTS ticket_war_shared_source CASCADE;
CREATE SERVER ticket_war_shared_source
  FOREIGN DATA WRAPPER postgres_fdw
  OPTIONS (host '$sourceHostSql', port '$SourcePort', dbname '$sourceDatabaseSql');
CREATE USER MAPPING FOR CURRENT_USER
  SERVER ticket_war_shared_source
  OPTIONS (user '$sourceUsernameSql', password '$sourcePasswordSql');
CREATE SCHEMA backfill_source;
IMPORT FOREIGN SCHEMA public LIMIT TO ($sourceTablesSql)
  FROM SERVER ticket_war_shared_source INTO backfill_source;

$CheckBody

DROP SCHEMA backfill_source CASCADE;
DROP SERVER ticket_war_shared_source CASCADE;
COMMIT;
"@

  Write-Host "Checking $Container target ownership ..." -ForegroundColor Cyan
  $sql | & docker exec -i $Container psql -v ON_ERROR_STOP=1 -U $Username -d $Database
  if ($LASTEXITCODE -ne 0) {
    throw "Target ownership check failed for $Container. No service database was backfilled."
  }
}

function Invoke-ServiceBackfill {
  param(
    [Parameter(Mandatory = $true)][string]$Container,
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$Username,
    [Parameter(Mandatory = $true)][string[]]$SourceTables,
    [string]$PreflightBody = "",
    [Parameter(Mandatory = $true)][string]$Body
  )

  Assert-ContainerRunning $Container
  $sourceHostSql = Escape-SqlLiteral $SourceHost
  $sourceDatabaseSql = Escape-SqlLiteral $SourceDatabase
  $sourceUsernameSql = Escape-SqlLiteral $SourceUsername
  $sourcePasswordSql = Escape-SqlLiteral $SourcePassword
  $sourceTablesSql = $SourceTables -join ", "

  $sql = @"
BEGIN;
CREATE EXTENSION IF NOT EXISTS postgres_fdw;
DROP SCHEMA IF EXISTS backfill_source CASCADE;
DROP SERVER IF EXISTS ticket_war_shared_source CASCADE;
CREATE SERVER ticket_war_shared_source
  FOREIGN DATA WRAPPER postgres_fdw
  OPTIONS (host '$sourceHostSql', port '$SourcePort', dbname '$sourceDatabaseSql');
CREATE USER MAPPING FOR CURRENT_USER
  SERVER ticket_war_shared_source
  OPTIONS (user '$sourceUsernameSql', password '$sourcePasswordSql');
CREATE SCHEMA backfill_source;
IMPORT FOREIGN SCHEMA public LIMIT TO ($sourceTablesSql)
  FROM SERVER ticket_war_shared_source INTO backfill_source;

$PreflightBody

$Body

DROP SCHEMA backfill_source CASCADE;
DROP SERVER ticket_war_shared_source CASCADE;
COMMIT;
"@

  Write-Host "Backfilling $Container ..." -ForegroundColor Cyan
  $sql | & docker exec -i $Container psql -v ON_ERROR_STOP=1 -U $Username -d $Database
  if ($LASTEXITCODE -ne 0) {
    throw "Backfill failed for $Container."
  }
}

# Validate every core target before any service receives a write. A backfill must never
# silently delete service-owned records that are absent from the shared compatibility DB.
Assert-IsolatedTargetClean `
  -Container "ticket-war-payment-db" `
  -Database $(if ($env:PAYMENT_ISOLATED_DB_NAME) { $env:PAYMENT_ISOLATED_DB_NAME } else { "ticket_payment" }) `
  -Username $(if ($env:PAYMENT_ISOLATED_DB_USERNAME) { $env:PAYMENT_ISOLATED_DB_USERNAME } else { "ticket_payment_user" }) `
  -SourceTables @("payments") `
  -CheckBody @'
DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM payments target
    LEFT JOIN backfill_source.payments source ON source.payment_request_id = target.payment_request_id
    WHERE source.payment_request_id IS NULL
  ) THEN
    RAISE EXCEPTION 'Isolated payment DB contains target-only rows. Recreate the isolated local DB or reconcile it explicitly before backfill.';
  END IF;
END $$;
'@

Assert-IsolatedTargetClean `
  -Container "ticket-war-reservation-db" `
  -Database $(if ($env:RESERVATION_ISOLATED_DB_NAME) { $env:RESERVATION_ISOLATED_DB_NAME } else { "ticket_reservation" }) `
  -Username $(if ($env:RESERVATION_ISOLATED_DB_USERNAME) { $env:RESERVATION_ISOLATED_DB_USERNAME } else { "ticket_reservation_user" }) `
  -SourceTables @("reservations") `
  -CheckBody @'
DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM reservations target
    LEFT JOIN backfill_source.reservations source ON source.id = target.id
    WHERE source.id IS NULL
  ) THEN
    RAISE EXCEPTION 'Isolated reservation DB contains target-only rows. Recreate the isolated local DB or reconcile it explicitly before backfill.';
  END IF;
END $$;
'@

Assert-IsolatedTargetClean `
  -Container "ticket-war-ticket-db" `
  -Database $(if ($env:TICKET_ISOLATED_DB_NAME) { $env:TICKET_ISOLATED_DB_NAME } else { "ticket_ticket" }) `
  -Username $(if ($env:TICKET_ISOLATED_DB_USERNAME) { $env:TICKET_ISOLATED_DB_USERNAME } else { "ticket_ticket_user" }) `
  -SourceTables @("tickets") `
  -CheckBody @'
DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM tickets target
    LEFT JOIN backfill_source.tickets source ON source.ticket_number = target.ticket_number
    WHERE source.ticket_number IS NULL
  ) THEN
    RAISE EXCEPTION 'Isolated ticket DB contains target-only rows. Recreate the isolated local DB or reconcile it explicitly before backfill.';
  END IF;
END $$;
'@

Invoke-ServiceBackfill `
  -Container "ticket-war-payment-db" `
  -Database $(if ($env:PAYMENT_ISOLATED_DB_NAME) { $env:PAYMENT_ISOLATED_DB_NAME } else { "ticket_payment" }) `
  -Username $(if ($env:PAYMENT_ISOLATED_DB_USERNAME) { $env:PAYMENT_ISOLATED_DB_USERNAME } else { "ticket_payment_user" }) `
  -SourceTables @("payments") `
  -PreflightBody @'
DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM payments target
    LEFT JOIN backfill_source.payments source ON source.payment_request_id = target.payment_request_id
    WHERE source.payment_request_id IS NULL
  ) THEN
    RAISE EXCEPTION 'Isolated payment DB contains target-only rows. Recreate the isolated local DB or reconcile it explicitly before backfill.';
  END IF;
END $$;
'@ `
  -Body @"
INSERT INTO payments (
  id, reservation_id, payment_request_id, idempotency_key, game_id, seat_id, user_id,
  amount, status, fail_reason, provider_code, provider_transaction_id, payment_method_type,
  payment_method_label, receipt_number, supply_amount, vat_amount, cash_receipt_requested,
  tax_invoice_requested, booking_channel, booking_audience_type, requested_at, responded_at,
  created_at, updated_at
)
SELECT id, reservation_id, payment_request_id, idempotency_key, game_id, seat_id, user_id,
  amount, status, fail_reason, provider_code, provider_transaction_id, payment_method_type,
  payment_method_label, receipt_number, supply_amount, vat_amount, cash_receipt_requested,
  tax_invoice_requested, booking_channel, booking_audience_type, requested_at, responded_at,
  created_at, updated_at
FROM backfill_source.payments
ON CONFLICT (payment_request_id) DO UPDATE SET
  status = EXCLUDED.status,
  fail_reason = EXCLUDED.fail_reason,
  provider_transaction_id = EXCLUDED.provider_transaction_id,
  payment_method_type = EXCLUDED.payment_method_type,
  payment_method_label = EXCLUDED.payment_method_label,
  receipt_number = EXCLUDED.receipt_number,
  supply_amount = EXCLUDED.supply_amount,
  vat_amount = EXCLUDED.vat_amount,
  responded_at = EXCLUDED.responded_at,
  updated_at = EXCLUDED.updated_at;
SELECT setval('payments_id_seq', COALESCE(MAX(id), 0) + 1, FALSE) FROM payments;
"@

Invoke-ServiceBackfill `
  -Container "ticket-war-reservation-db" `
  -Database $(if ($env:RESERVATION_ISOLATED_DB_NAME) { $env:RESERVATION_ISOLATED_DB_NAME } else { "ticket_reservation" }) `
  -Username $(if ($env:RESERVATION_ISOLATED_DB_USERNAME) { $env:RESERVATION_ISOLATED_DB_USERNAME } else { "ticket_reservation_user" }) `
  -SourceTables @("reservations", "seats", "games", "stadium_reservation_policies", "game_settlements") `
  -PreflightBody @'
DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM reservations target
    LEFT JOIN backfill_source.reservations source ON source.id = target.id
    WHERE source.id IS NULL
  ) THEN
    RAISE EXCEPTION 'Isolated reservation DB contains target-only rows. Recreate the isolated local DB or reconcile it explicitly before backfill.';
  END IF;
END $$;
'@ `
  -Body @"
INSERT INTO reservation_seat_inventory (seat_id, status, updated_at)
SELECT id, status, updated_at FROM backfill_source.seats
ON CONFLICT (seat_id) DO UPDATE SET status = EXCLUDED.status, updated_at = EXCLUDED.updated_at;

INSERT INTO reservation_seat_catalog (seat_id, game_id, status, price, updated_at)
SELECT id, game_id, status, price, updated_at FROM backfill_source.seats
ON CONFLICT (seat_id) DO UPDATE SET
  game_id = EXCLUDED.game_id,
  status = EXCLUDED.status,
  price = EXCLUDED.price,
  updated_at = EXCLUDED.updated_at;

INSERT INTO reservation_seat_identity (
    seat_id, game_id, home_team, season_year, starts_at, stadium_name, section, row_label, seat_number, source_status, away_team, game_status, game_status_reason
)
SELECT s.id, s.game_id, g.home_team, EXTRACT(YEAR FROM g.starts_at AT TIME ZONE 'Asia/Seoul')::integer,
    g.starts_at, g.stadium_name, s.section, s.row_label, s.seat_number, s.status, g.away_team, g.status, g.status_reason
FROM backfill_source.seats s JOIN backfill_source.games g ON g.id = s.game_id
ON CONFLICT (seat_id) DO UPDATE SET
  game_id = EXCLUDED.game_id, home_team = EXCLUDED.home_team, season_year = EXCLUDED.season_year,
  starts_at = EXCLUDED.starts_at, stadium_name = EXCLUDED.stadium_name, section = EXCLUDED.section,
    row_label = EXCLUDED.row_label, seat_number = EXCLUDED.seat_number, source_status = EXCLUDED.source_status,
    away_team = EXCLUDED.away_team, game_status = EXCLUDED.game_status, game_status_reason = EXCLUDED.game_status_reason;

INSERT INTO reservation_game_payment_policies (
  game_id, starts_at, cancellation_deadline_minutes_before_game, settlement_closed, updated_at
)
SELECT
  g.id,
  g.starts_at,
  COALESCE(policy.cancellation_deadline_minutes_before_game, 30),
  COALESCE(settlement.status = 'CLOSED', FALSE),
  g.updated_at
FROM backfill_source.games g
LEFT JOIN backfill_source.stadium_reservation_policies policy ON policy.stadium_name = g.stadium_name
LEFT JOIN backfill_source.game_settlements settlement ON settlement.game_id = g.id
ON CONFLICT (game_id) DO UPDATE SET
  starts_at = EXCLUDED.starts_at,
  cancellation_deadline_minutes_before_game = EXCLUDED.cancellation_deadline_minutes_before_game,
  settlement_closed = EXCLUDED.settlement_closed,
  updated_at = EXCLUDED.updated_at;

INSERT INTO reservations (
  id, user_id, game_id, seat_id, status, hold_expires_at, confirmed_at, cancelled_at,
  failure_reason, booking_channel, booking_audience_type, price_snapshot, ticket_type,
  delivery_method, created_at, updated_at
)
SELECT id, user_id, game_id, seat_id, status, hold_expires_at, confirmed_at, cancelled_at,
  failure_reason, booking_channel, booking_audience_type, price_snapshot, ticket_type,
  delivery_method, created_at, updated_at
FROM backfill_source.reservations
ON CONFLICT (id) DO UPDATE SET
  status = EXCLUDED.status,
  hold_expires_at = EXCLUDED.hold_expires_at,
  confirmed_at = EXCLUDED.confirmed_at,
  cancelled_at = EXCLUDED.cancelled_at,
  failure_reason = EXCLUDED.failure_reason,
  updated_at = EXCLUDED.updated_at;
SELECT setval('reservation_id_seq', COALESCE(MAX(id), 0) + 1, FALSE) FROM reservations;
"@

Invoke-ServiceBackfill `
  -Container "ticket-war-ticket-db" `
  -Database $(if ($env:TICKET_ISOLATED_DB_NAME) { $env:TICKET_ISOLATED_DB_NAME } else { "ticket_ticket" }) `
  -Username $(if ($env:TICKET_ISOLATED_DB_USERNAME) { $env:TICKET_ISOLATED_DB_USERNAME } else { "ticket_ticket_user" }) `
  -SourceTables @("tickets") `
  -PreflightBody @'
DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM tickets target
    LEFT JOIN backfill_source.tickets source ON source.ticket_number = target.ticket_number
    WHERE source.ticket_number IS NULL
  ) THEN
    RAISE EXCEPTION 'Isolated ticket DB contains target-only rows. Recreate the isolated local DB or reconcile it explicitly before backfill.';
  END IF;
END $$;
'@ `
  -Body @"
INSERT INTO tickets (
  id, reservation_id, payment_id, payment_request_id, ticket_number, qr_nonce, status,
  user_id, owner_user_id, game_id, seat_id, delivery_method, booking_channel,
  booking_audience_type, issued_at, checked_in_at, checked_in_gate,
  checked_in_by_admin_id, cancelled_at, created_at, updated_at
)
SELECT id, reservation_id, payment_id, payment_request_id, ticket_number, qr_nonce, status,
  user_id, owner_user_id, game_id, seat_id, delivery_method, booking_channel,
  booking_audience_type, issued_at, checked_in_at, checked_in_gate,
  checked_in_by_admin_id, cancelled_at, created_at, updated_at
FROM backfill_source.tickets
ON CONFLICT (ticket_number) DO UPDATE SET
  status = EXCLUDED.status,
  owner_user_id = EXCLUDED.owner_user_id,
  checked_in_at = EXCLUDED.checked_in_at,
  checked_in_gate = EXCLUDED.checked_in_gate,
  checked_in_by_admin_id = EXCLUDED.checked_in_by_admin_id,
  cancelled_at = EXCLUDED.cancelled_at,
  updated_at = EXCLUDED.updated_at;
SELECT setval(pg_get_serial_sequence('tickets', 'id'), COALESCE(MAX(id), 1), MAX(id) IS NOT NULL)
FROM tickets;
"@

Invoke-ServiceBackfill `
  -Container "ticket-war-notification-db" `
  -Database $(if ($env:NOTIFICATION_ISOLATED_DB_NAME) { $env:NOTIFICATION_ISOLATED_DB_NAME } else { "ticket_notification" }) `
  -Username $(if ($env:NOTIFICATION_ISOLATED_DB_USERNAME) { $env:NOTIFICATION_ISOLATED_DB_USERNAME } else { "ticket_notification_user" }) `
  -SourceTables @("users", "notification_preferences", "user_notifications") `
  -Body @"
INSERT INTO notification_user_contacts (id, email, phone_number, updated_at)
SELECT id, email, phone_number, COALESCE(updated_at, NOW()) FROM backfill_source.users
ON CONFLICT (id) DO UPDATE SET
  email = EXCLUDED.email, phone_number = EXCLUDED.phone_number, updated_at = EXCLUDED.updated_at;

INSERT INTO notification_preferences
SELECT * FROM backfill_source.notification_preferences
ON CONFLICT (user_id) DO UPDATE SET
  email_enabled = EXCLUDED.email_enabled,
  sms_enabled = EXCLUDED.sms_enabled,
  phone_number = EXCLUDED.phone_number,
  payment_notifications_enabled = EXCLUDED.payment_notifications_enabled,
  refund_notifications_enabled = EXCLUDED.refund_notifications_enabled,
  resale_offer_notifications_enabled = EXCLUDED.resale_offer_notifications_enabled,
  game_change_notifications_enabled = EXCLUDED.game_change_notifications_enabled,
  inquiry_notifications_enabled = EXCLUDED.inquiry_notifications_enabled,
  updated_at = EXCLUDED.updated_at;

INSERT INTO user_notifications
SELECT * FROM backfill_source.user_notifications
ON CONFLICT (dedupe_key) DO NOTHING;
SELECT setval(pg_get_serial_sequence('user_notifications', 'id'), COALESCE(MAX(id), 1),
  MAX(id) IS NOT NULL) FROM user_notifications;
"@

Invoke-ServiceBackfill `
  -Container "ticket-war-reporting-db" `
  -Database $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  -Username $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  -SourceTables @("games", "stadium_reservation_policies", "seats", "payments", "reservations", "tickets", "game_settlements", "admin_audit_logs", "user_notifications", "support_inquiries") `
  -Body @"
INSERT INTO reporting_games (
  game_id, home_team, away_team, stadium_name, starts_at, status,
  open_minutes_before_game, close_minutes_before_game, updated_at
)
SELECT g.id, g.home_team, g.away_team, g.stadium_name, g.starts_at, g.status,
  p.open_minutes_before_game, p.close_minutes_before_game, g.updated_at
FROM backfill_source.games g
LEFT JOIN backfill_source.stadium_reservation_policies p ON p.stadium_name = g.stadium_name
ON CONFLICT (game_id) DO UPDATE SET
  starts_at = EXCLUDED.starts_at, status = EXCLUDED.status, updated_at = EXCLUDED.updated_at;

INSERT INTO reporting_seats (
  seat_id, game_id, seat_grade, status, metadata_updated_at, updated_at
)
SELECT id, game_id, grade, status, updated_at, updated_at FROM backfill_source.seats
ON CONFLICT (seat_id) DO UPDATE SET
  game_id = EXCLUDED.game_id, seat_grade = EXCLUDED.seat_grade,
  status = EXCLUDED.status, metadata_updated_at = EXCLUDED.metadata_updated_at,
  updated_at = EXCLUDED.updated_at;

INSERT INTO reporting_payments (
  payment_request_id, provider_transaction_id, status, amount, payment_method_type,
  booking_channel, game_id, seat_id, seat_grade, occurred_at, updated_at
)
SELECT p.payment_request_id, p.provider_transaction_id, p.status, p.amount,
  p.payment_method_type, COALESCE(p.booking_channel, r.booking_channel, 'ONLINE'),
  r.game_id, r.seat_id, s.grade,
  COALESCE(p.responded_at, p.requested_at, p.created_at), p.updated_at
FROM backfill_source.payments p
JOIN backfill_source.reservations r ON r.id = p.reservation_id
JOIN backfill_source.seats s ON s.id = r.seat_id
ON CONFLICT (payment_request_id) DO UPDATE SET
  status = EXCLUDED.status, amount = EXCLUDED.amount,
  provider_transaction_id = EXCLUDED.provider_transaction_id,
  payment_method_type = EXCLUDED.payment_method_type,
  booking_channel = EXCLUDED.booking_channel,
  occurred_at = EXCLUDED.occurred_at, updated_at = EXCLUDED.updated_at;

INSERT INTO reporting_tickets (
  ticket_number, status, game_id, seat_id, owner_user_id, delivery_method, updated_at
)
SELECT ticket_number, status, game_id, seat_id, COALESCE(owner_user_id, user_id),
  delivery_method, updated_at
FROM backfill_source.tickets
ON CONFLICT (ticket_number) DO UPDATE SET
  status = EXCLUDED.status,
  game_id = EXCLUDED.game_id,
  seat_id = EXCLUDED.seat_id,
  owner_user_id = EXCLUDED.owner_user_id,
  delivery_method = EXCLUDED.delivery_method,
  updated_at = EXCLUDED.updated_at;

INSERT INTO reporting_operational_failures (source, failure_count, pending_count, updated_at)
VALUES
  ('notification', (SELECT COUNT(*) FROM backfill_source.user_notifications
    WHERE email_status IN ('FAILED', 'PERMANENTLY_FAILED')
       OR sms_status IN ('FAILED', 'PERMANENTLY_FAILED')), 0, NOW()),
  ('support-inquiry', 0, (SELECT COUNT(*) FROM backfill_source.support_inquiries
    WHERE status IN ('RECEIVED', 'IN_PROGRESS')), NOW())
ON CONFLICT (source) DO UPDATE SET
  failure_count = EXCLUDED.failure_count,
  pending_count = EXCLUDED.pending_count,
  updated_at = EXCLUDED.updated_at;

INSERT INTO game_settlements SELECT * FROM backfill_source.game_settlements
ON CONFLICT (game_id) DO UPDATE SET
  status = EXCLUDED.status, validation_status = EXCLUDED.validation_status,
  updated_at = EXCLUDED.updated_at;
INSERT INTO admin_audit_logs (
  id, actor_id, actor_role, action, target_type, target_id, reason, trace_id, created_at
)
SELECT id, actor_id, actor_role, action, target_type, target_id, reason, trace_id, created_at
FROM backfill_source.admin_audit_logs
ON CONFLICT (id) DO NOTHING;
SELECT setval(pg_get_serial_sequence('game_settlements', 'id'), COALESCE(MAX(id), 1),
  MAX(id) IS NOT NULL) FROM game_settlements;
SELECT setval(pg_get_serial_sequence('admin_audit_logs', 'id'), COALESCE(MAX(id), 1),
  MAX(id) IS NOT NULL) FROM admin_audit_logs;
"@

Write-Host "Isolated service database backfill completed." -ForegroundColor Green
