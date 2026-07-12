DO $$
DECLARE
  fixture_user_id BIGINT;
  fixture_game_id BIGINT;
  fixture_seat_id BIGINT;
  fixture_price INTEGER;
  fixture_reservation_id BIGINT;
  fixture_payment_id BIGINT;
  existing_idempotency_key VARCHAR(120);
  existing_policy_name VARCHAR(160);
BEGIN
  SELECT id INTO fixture_user_id FROM users ORDER BY id LIMIT 1;
  IF fixture_user_id IS NULL THEN
    RAISE EXCEPTION 'At least one user is required for the MSA cutover fixture.';
  END IF;

  SELECT p.reservation_id, p.idempotency_key
  INTO fixture_reservation_id, existing_idempotency_key
  FROM payments p
  WHERE p.payment_request_id = 'msa-cutover-fixture-payment-v1';

  IF fixture_reservation_id IS NOT NULL THEN
    IF existing_idempotency_key <> 'msa-cutover-fixture-idempotency-v1' THEN
      RAISE EXCEPTION 'The fixture payment key is already owned by non-fixture data.';
    END IF;

    SELECT r.seat_id, r.game_id, r.pricing_policy_name
    INTO fixture_seat_id, fixture_game_id, existing_policy_name
    FROM reservations r
    WHERE r.id = fixture_reservation_id;

    IF fixture_seat_id IS NULL OR existing_policy_name <> 'MSA cutover fixture' THEN
      RAISE EXCEPTION 'The fixture reservation reference is missing or owned by non-fixture data.';
    END IF;
  ELSE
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

    IF fixture_seat_id IS NULL THEN
      RAISE EXCEPTION 'An available seat is required for the MSA cutover fixture.';
    END IF;

    SELECT price INTO fixture_price FROM seats WHERE id = fixture_seat_id;

    INSERT INTO reservations (
      user_id, game_id, seat_id, status, hold_expires_at, confirmed_at, cancelled_at,
      failure_reason, created_at, updated_at, booking_channel, booking_audience_type,
      price_snapshot, ticket_type, base_price_snapshot, discount_amount_snapshot,
      pricing_policy_name, promotion_code, promotion_discount_amount_snapshot, delivery_method
    ) VALUES (
      fixture_user_id, fixture_game_id, fixture_seat_id, 'CONFIRMED', NULL, NOW(), NULL,
      NULL, NOW(), NOW(), 'ONLINE', 'GENERAL', fixture_price, 'ADULT', fixture_price, 0,
      'MSA cutover fixture', NULL, 0, 'MOBILE_QR'
    )
    RETURNING id INTO fixture_reservation_id;
  END IF;

  SELECT price INTO fixture_price FROM seats WHERE id = fixture_seat_id;

  INSERT INTO payments (
    reservation_id, payment_request_id, idempotency_key, amount, status,
    requested_at, responded_at, fail_reason, created_at, updated_at, booking_channel,
    booking_audience_type, provider_code, provider_transaction_id, payment_method_type,
    payment_method_label, receipt_number, supply_amount, vat_amount, cash_receipt_requested,
    tax_invoice_requested, game_id, seat_id, user_id
  ) VALUES (
    fixture_reservation_id, 'msa-cutover-fixture-payment-v1',
    'msa-cutover-fixture-idempotency-v1', fixture_price, 'SUCCESS', NOW(), NOW(), NULL,
    NOW(), NOW(), 'ONLINE', 'GENERAL', 'TICKET_WAR_SANDBOX',
    'msa-cutover-fixture-transaction-v1', 'CARD', '신용/체크카드',
    'MSA-CUTOVER-RECEIPT-1', fixture_price - (fixture_price / 11), fixture_price / 11,
    FALSE, FALSE, fixture_game_id, fixture_seat_id, fixture_user_id
  )
  ON CONFLICT (payment_request_id) DO UPDATE SET
    amount = EXCLUDED.amount,
    status = EXCLUDED.status,
    provider_transaction_id = EXCLUDED.provider_transaction_id,
    responded_at = EXCLUDED.responded_at,
    updated_at = EXCLUDED.updated_at
  WHERE payments.idempotency_key = 'msa-cutover-fixture-idempotency-v1'
  RETURNING id INTO fixture_payment_id;

  IF fixture_payment_id IS NULL THEN
    RAISE EXCEPTION 'The fixture payment key is already owned by non-fixture data.';
  END IF;

  INSERT INTO tickets (
    reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at,
    checked_in_at, checked_in_gate, checked_in_by_admin_id, cancelled_at,
    created_at, updated_at, owner_user_id, booking_channel, booking_audience_type,
    delivery_method, payment_request_id, user_id, game_id, seat_id
  ) VALUES (
    fixture_reservation_id, fixture_payment_id, 'MSA-CUTOVER-TICKET-1',
    'msa-cutover-qr-nonce-v1', 'ISSUED', NOW(), NULL, NULL, NULL, NULL,
    NOW(), NOW(), fixture_user_id, 'ONLINE', 'GENERAL', 'MOBILE_QR',
    'msa-cutover-fixture-payment-v1', fixture_user_id, fixture_game_id, fixture_seat_id
  )
  ON CONFLICT (ticket_number) DO UPDATE SET
    status = EXCLUDED.status,
    owner_user_id = EXCLUDED.owner_user_id,
    updated_at = EXCLUDED.updated_at
  WHERE tickets.payment_request_id = 'msa-cutover-fixture-payment-v1';

  IF NOT FOUND THEN
    RAISE EXCEPTION 'The fixture ticket number is already owned by non-fixture data.';
  END IF;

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
END $$;
