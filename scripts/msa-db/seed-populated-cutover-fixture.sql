DO $$
DECLARE
  fixture_user_id BIGINT;
  fixture_game_id BIGINT;
  fixture_seat_id BIGINT;
  fixture_price INTEGER;
BEGIN
  SELECT id INTO fixture_user_id FROM users ORDER BY id LIMIT 1;
  IF fixture_user_id IS NULL THEN
    RAISE EXCEPTION 'At least one user is required for the MSA cutover fixture.';
  END IF;

  SELECT seat_id, game_id
  INTO fixture_seat_id, fixture_game_id
  FROM reservations
  WHERE id = 900000001;

  IF fixture_seat_id IS NULL THEN
    SELECT s.id, s.game_id
    INTO fixture_seat_id, fixture_game_id
    FROM seats s
    WHERE s.status = 'AVAILABLE'
      AND NOT EXISTS (
        SELECT 1 FROM reservations r
        WHERE r.seat_id = s.id
          AND r.status IN ('HELD', 'PAYMENT_PENDING', 'CONFIRMED')
      )
    ORDER BY s.game_id, s.id
    LIMIT 1;
  END IF;

  IF fixture_seat_id IS NULL THEN
    RAISE EXCEPTION 'An available seat is required for the MSA cutover fixture.';
  END IF;

  SELECT price INTO fixture_price FROM seats WHERE id = fixture_seat_id;

  INSERT INTO reservations (
    id, user_id, game_id, seat_id, status, hold_expires_at, confirmed_at, cancelled_at,
    failure_reason, created_at, updated_at, booking_channel, booking_audience_type,
    price_snapshot, ticket_type, base_price_snapshot, discount_amount_snapshot,
    pricing_policy_name, promotion_code, promotion_discount_amount_snapshot, delivery_method
  ) VALUES (
    900000001, fixture_user_id, fixture_game_id, fixture_seat_id, 'CONFIRMED', NULL, NOW(), NULL,
    NULL, NOW(), NOW(), 'ONLINE', 'GENERAL', fixture_price, 'ADULT', fixture_price, 0,
    'MSA cutover fixture', NULL, 0, 'MOBILE_QR'
  )
  ON CONFLICT (id) DO UPDATE SET
    user_id = EXCLUDED.user_id,
    game_id = EXCLUDED.game_id,
    seat_id = EXCLUDED.seat_id,
    status = EXCLUDED.status,
    confirmed_at = EXCLUDED.confirmed_at,
    price_snapshot = EXCLUDED.price_snapshot,
    base_price_snapshot = EXCLUDED.base_price_snapshot,
    updated_at = EXCLUDED.updated_at;

  INSERT INTO payments (
    id, reservation_id, payment_request_id, idempotency_key, amount, status,
    requested_at, responded_at, fail_reason, created_at, updated_at, booking_channel,
    booking_audience_type, provider_code, provider_transaction_id, payment_method_type,
    payment_method_label, receipt_number, supply_amount, vat_amount, cash_receipt_requested,
    tax_invoice_requested, game_id, seat_id, user_id
  ) VALUES (
    900000001, 900000001, 'msa-cutover-fixture-payment-v1',
    'msa-cutover-fixture-idempotency-v1', fixture_price, 'SUCCESS', NOW(), NOW(), NULL,
    NOW(), NOW(), 'ONLINE', 'GENERAL', 'TICKET_WAR_SANDBOX',
    'msa-cutover-fixture-transaction-v1', 'CARD', '신용/체크카드',
    'MSA-CUTOVER-RECEIPT-1', fixture_price - (fixture_price / 11), fixture_price / 11,
    FALSE, FALSE, fixture_game_id, fixture_seat_id, fixture_user_id
  )
  ON CONFLICT (payment_request_id) DO UPDATE SET
    reservation_id = EXCLUDED.reservation_id,
    amount = EXCLUDED.amount,
    status = EXCLUDED.status,
    provider_transaction_id = EXCLUDED.provider_transaction_id,
    responded_at = EXCLUDED.responded_at,
    updated_at = EXCLUDED.updated_at;

  INSERT INTO tickets (
    id, reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at,
    checked_in_at, checked_in_gate, checked_in_by_admin_id, cancelled_at,
    created_at, updated_at, owner_user_id, booking_channel, booking_audience_type,
    delivery_method, payment_request_id, user_id, game_id, seat_id
  ) VALUES (
    900000001, 900000001, 900000001, 'MSA-CUTOVER-TICKET-1',
    'msa-cutover-qr-nonce-v1', 'ISSUED', NOW(), NULL, NULL, NULL, NULL,
    NOW(), NOW(), fixture_user_id, 'ONLINE', 'GENERAL', 'MOBILE_QR',
    'msa-cutover-fixture-payment-v1', fixture_user_id, fixture_game_id, fixture_seat_id
  )
  ON CONFLICT (ticket_number) DO UPDATE SET
    reservation_id = EXCLUDED.reservation_id,
    payment_id = EXCLUDED.payment_id,
    status = EXCLUDED.status,
    owner_user_id = EXCLUDED.owner_user_id,
    game_id = EXCLUDED.game_id,
    seat_id = EXCLUDED.seat_id,
    updated_at = EXCLUDED.updated_at;

  INSERT INTO notification_preferences (
    user_id, email_enabled, sms_enabled, phone_number, payment_notifications_enabled,
    refund_notifications_enabled, resale_offer_notifications_enabled,
    game_change_notifications_enabled, inquiry_notifications_enabled, created_at, updated_at
  ) VALUES (
    fixture_user_id, TRUE, FALSE, NULL, TRUE, TRUE, TRUE, TRUE, TRUE, NOW(), NOW()
  )
  ON CONFLICT (user_id) DO NOTHING;

  INSERT INTO user_notifications (
    user_id, type, title, body, target_type, target_id, dedupe_key, read, read_at,
    created_at, email_status, email_sent_at, email_failure_message, email_retry_count,
    email_next_attempt_at, email_last_attempt_at, sms_status, sms_sent_at,
    sms_failure_message, sms_retry_count, sms_next_attempt_at, sms_last_attempt_at
  ) VALUES (
    fixture_user_id, 'PAYMENT_SUCCESS', 'MSA 전환 결제 완료',
    'MSA 전환 리허설용 결제가 완료되었습니다.', 'PAYMENT',
    'msa-cutover-fixture-payment-v1', 'msa-cutover-fixture-notification-v1', FALSE, NULL,
    NOW(), 'PENDING', NULL, NULL, 0, NOW(), NULL, 'SKIPPED', NULL, NULL, 0, NULL, NULL
  )
  ON CONFLICT (dedupe_key) DO NOTHING;

  UPDATE seats SET status = 'BOOKED', updated_at = NOW() WHERE id = fixture_seat_id;

  PERFORM setval(pg_get_serial_sequence('reservations', 'id'), GREATEST(MAX(id), 900000001), TRUE)
  FROM reservations;
  PERFORM setval(pg_get_serial_sequence('payments', 'id'), GREATEST(MAX(id), 900000001), TRUE)
  FROM payments;
  PERFORM setval(pg_get_serial_sequence('tickets', 'id'), GREATEST(MAX(id), 900000001), TRUE)
  FROM tickets;
END $$;
