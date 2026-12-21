-- Local-only operations validation seed data.
-- This script deletes and recreates only simulation-owned rows (sim_* prefixes and simulation game/users).

BEGIN;

-- Upgrade the old fixture identity before its existing local-only cleanup.
UPDATE games SET home_team = 'LG 트윈스', away_team = '두산 베어스', stadium_name = '잠실 야구장'
WHERE home_team = 'Simulation Bears' AND away_team = 'Simulation Twins'
  AND stadium_name = 'Simulation Park' AND status_reason = 'Local operations validation scenario';

WITH sim_users AS (
  SELECT id FROM users WHERE email LIKE 'sim-%@example.com'
), sim_games AS (
  SELECT id
  FROM games
  WHERE home_team = 'LG 트윈스'
    AND away_team = '두산 베어스'
    AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
), sim_reservations AS (
  SELECT r.id
  FROM reservations r
  WHERE r.game_id IN (SELECT id FROM sim_games)
     OR r.user_id IN (SELECT id FROM sim_users)
), sim_payments AS (
  SELECT p.id
  FROM payments p
  WHERE p.payment_request_id LIKE 'sim_pay_%'
     OR p.reservation_id IN (SELECT id FROM sim_reservations)
), sim_waitlist AS (
  SELECT id FROM resale_waitlist_entries WHERE user_id IN (SELECT id FROM sim_users)
)
DELETE FROM resale_offers
WHERE waitlist_entry_id IN (SELECT id FROM sim_waitlist)
   OR user_id IN (SELECT id FROM sim_users)
   OR game_id IN (SELECT id FROM sim_games)
   OR reservation_id IN (SELECT id FROM sim_reservations);

WITH sim_users AS (
  SELECT id FROM users WHERE email LIKE 'sim-%@example.com'
), sim_games AS (
  SELECT id
  FROM games
  WHERE home_team = 'LG 트윈스'
    AND away_team = '두산 베어스'
    AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
)
DELETE FROM resale_waitlist_entries
WHERE user_id IN (SELECT id FROM sim_users)
   OR game_id IN (SELECT id FROM sim_games);

WITH sim_users AS (
  SELECT id FROM users WHERE email LIKE 'sim-%@example.com'
)
DELETE FROM user_notifications
WHERE dedupe_key LIKE 'sim_%'
   OR user_id IN (SELECT id FROM sim_users);

DELETE FROM admin_audit_logs
WHERE trace_id LIKE 'sim-%'
   OR target_id LIKE 'sim_%';

WITH sim_users AS (
  SELECT id FROM users WHERE email LIKE 'sim-%@example.com'
), sim_games AS (
  SELECT id
  FROM games
  WHERE home_team = 'LG 트윈스'
    AND away_team = '두산 베어스'
    AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
), sim_reservations AS (
  SELECT r.id
  FROM reservations r
  WHERE r.game_id IN (SELECT id FROM sim_games)
     OR r.user_id IN (SELECT id FROM sim_users)
), sim_payments AS (
  SELECT p.id
  FROM payments p
  WHERE p.payment_request_id LIKE 'sim_pay_%'
     OR p.reservation_id IN (SELECT id FROM sim_reservations)
)
DELETE FROM tickets
WHERE ticket_number LIKE 'sim_tk_%'
   OR reservation_id IN (SELECT id FROM sim_reservations)
   OR payment_id IN (SELECT id FROM sim_payments);

WITH sim_users AS (
  SELECT id FROM users WHERE email LIKE 'sim-%@example.com'
), sim_games AS (
  SELECT id
  FROM games
  WHERE home_team = 'LG 트윈스'
    AND away_team = '두산 베어스'
    AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
), sim_reservations AS (
  SELECT r.id
  FROM reservations r
  WHERE r.game_id IN (SELECT id FROM sim_games)
     OR r.user_id IN (SELECT id FROM sim_users)
)
DELETE FROM payments
WHERE payment_request_id LIKE 'sim_pay_%'
   OR reservation_id IN (SELECT id FROM sim_reservations);

WITH sim_users AS (
  SELECT id FROM users WHERE email LIKE 'sim-%@example.com'
), sim_games AS (
  SELECT id
  FROM games
  WHERE home_team = 'LG 트윈스'
    AND away_team = '두산 베어스'
    AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
)
DELETE FROM reservations
WHERE game_id IN (SELECT id FROM sim_games)
   OR user_id IN (SELECT id FROM sim_users);

WITH sim_games AS (
  SELECT id
  FROM games
  WHERE home_team = 'LG 트윈스'
    AND away_team = '두산 베어스'
    AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
)
DELETE FROM seats
WHERE game_id IN (SELECT id FROM sim_games);

DELETE FROM games
WHERE home_team = 'LG 트윈스'
  AND away_team = '두산 베어스'
  AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario';

DELETE FROM users
WHERE email LIKE 'sim-%@example.com';

-- Password for every simulation account: password
-- BCrypt hash is intentionally local-only and must not be reused in production.
INSERT INTO users (email, password, role, created_at, updated_at)
VALUES
  ('sim-user@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'USER', NOW(), NOW()),
  ('sim-browser@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'USER', NOW(), NOW()),
  ('sim-gift-recipient@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'USER', NOW(), NOW()),
  ('sim-resale-user@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'USER', NOW(), NOW()),
  ('sim-ops@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'OPS_ADMIN', NOW(), NOW()),
  ('sim-policy@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'POLICY_ADMIN', NOW(), NOW()),
  ('sim-game@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'GAME_ADMIN', NOW(), NOW()),
  ('sim-seat@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'SEAT_ADMIN', NOW(), NOW()),
  ('sim-payment@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'PAYMENT_ADMIN', NOW(), NOW()),
  ('sim-box@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'BOX_OFFICE_ADMIN', NOW(), NOW()),
  ('sim-gate@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'GATE_ADMIN', NOW(), NOW()),
  ('sim-auditor@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'AUDITOR', NOW(), NOW()),
  ('sim-super@example.com', '$2a$10$BbeImCquq2ykX1JNhTgV5OpR7CwqvZDGlwka31dgOiaQnclWYb4Lm', 'SUPER_ADMIN', NOW(), NOW());

WITH game_row AS (
  INSERT INTO games (home_team, away_team, starts_at, stadium_name, status, status_reason, created_at, updated_at)
  -- General booking opens at 11:00 KST seven calendar days before the game.
  -- Six days keeps the fixture bookable even during the early-morning CI run.
  VALUES ('LG 트윈스', '두산 베어스', NOW() + INTERVAL '6 days', '잠실 야구장', 'SCHEDULED', 'Local operations validation scenario', NOW(), NOW())
  RETURNING id
), sections AS (
  SELECT * FROM (VALUES
    ('SIM-R', 'A', 'R', 120000, 1, 8),
    ('SIM-S', 'B', 'S', 90000, 1, 8),
    ('SIM-A', 'C', 'A', 60000, 1, 8)
  ) AS v(section, row_label, grade, price, start_no, end_no)
)
INSERT INTO seats (game_id, section, row_label, seat_number, grade, price, status, version, created_at, updated_at)
SELECT game_row.id, sections.section, sections.row_label, seat_no, sections.grade, sections.price, 'AVAILABLE', 0, NOW(), NOW()
FROM game_row
CROSS JOIN sections
CROSS JOIN LATERAL generate_series(sections.start_no, sections.end_no) AS seat_no;

-- Confirmed online booking.
WITH u AS (SELECT id FROM users WHERE email = 'sim-user@example.com'),
     g AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'),
     s AS (SELECT id, price FROM seats WHERE game_id = (SELECT id FROM g) AND section = 'SIM-R' AND row_label = 'A' AND seat_number = 1),
     r AS (
       INSERT INTO reservations (user_id, game_id, seat_id, status, confirmed_at, booking_channel, booking_audience_type, price_snapshot, base_price_snapshot, discount_amount_snapshot, promotion_discount_amount_snapshot, ticket_type, delivery_method, created_at, updated_at)
       SELECT u.id, g.id, s.id, 'CONFIRMED', NOW() - INTERVAL '1 day', 'ONLINE', 'GENERAL', s.price, s.price, 0, 0, 'ADULT', 'MOBILE_QR', NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
       FROM u, g, s
       RETURNING id, user_id, game_id, seat_id, price_snapshot, booking_channel, booking_audience_type
     ),
     p AS (
       INSERT INTO payments (reservation_id, payment_request_id, idempotency_key, amount, status, requested_at, responded_at, booking_channel, booking_audience_type, provider_code, payment_method_type, cash_receipt_requested, tax_invoice_requested, game_id, seat_id, user_id, created_at, updated_at)
       SELECT r.id, 'sim_pay_online_1', 'sim_idem_online_1', r.price_snapshot, 'SUCCESS', NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day', r.booking_channel, r.booking_audience_type, 'TICKET_WAR_SANDBOX', 'CARD', FALSE, FALSE, r.game_id, r.seat_id, r.user_id, NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
       FROM r
       RETURNING id, reservation_id, payment_request_id, booking_channel, booking_audience_type
     )
INSERT INTO tickets (reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at, owner_user_id, gift_status, booking_channel, booking_audience_type, delivery_method, payment_request_id, user_id, game_id, seat_id, created_at, updated_at)
SELECT p.reservation_id, p.id, 'sim_tk_online_1', 'sim_nonce_online_1', 'ISSUED', NOW() - INTERVAL '1 day', r.user_id, 'NONE', p.booking_channel, p.booking_audience_type, 'MOBILE_QR', p.payment_request_id, r.user_id, r.game_id, r.seat_id, NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
FROM p JOIN r ON r.id = p.reservation_id;

-- Multi-seat online booking.
WITH u AS (SELECT id FROM users WHERE email = 'sim-user@example.com'),
     g AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'),
     selected_seats AS (
       SELECT id, price, ROW_NUMBER() OVER (ORDER BY seat_number) AS rn
       FROM seats
       WHERE game_id = (SELECT id FROM g) AND section = 'SIM-R' AND row_label = 'A' AND seat_number IN (2, 3)
     ),
     r AS (
       INSERT INTO reservations (user_id, game_id, seat_id, status, confirmed_at, booking_channel, booking_audience_type, price_snapshot, base_price_snapshot, discount_amount_snapshot, promotion_discount_amount_snapshot, ticket_type, delivery_method, created_at, updated_at)
       SELECT u.id, g.id, s.id, 'CONFIRMED', NOW() - INTERVAL '12 hours', 'ONLINE', 'GENERAL', s.price, s.price, 0, 0, 'ADULT', 'MOBILE_QR', NOW() - INTERVAL '12 hours', NOW() - INTERVAL '12 hours'
       FROM u, g, selected_seats s
       RETURNING id, user_id, game_id, seat_id, price_snapshot, booking_channel, booking_audience_type
     ),
     p AS (
       INSERT INTO payments (reservation_id, payment_request_id, idempotency_key, amount, status, requested_at, responded_at, booking_channel, booking_audience_type, provider_code, payment_method_type, cash_receipt_requested, tax_invoice_requested, game_id, seat_id, user_id, created_at, updated_at)
       SELECT r.id, 'sim_pay_multi_' || ROW_NUMBER() OVER (ORDER BY r.id), 'sim_idem_multi_' || ROW_NUMBER() OVER (ORDER BY r.id), r.price_snapshot, 'SUCCESS', NOW() - INTERVAL '12 hours', NOW() - INTERVAL '12 hours', r.booking_channel, r.booking_audience_type, 'TICKET_WAR_SANDBOX', 'CARD', FALSE, FALSE, r.game_id, r.seat_id, r.user_id, NOW() - INTERVAL '12 hours', NOW() - INTERVAL '12 hours'
       FROM r
       RETURNING id, reservation_id, payment_request_id, booking_channel, booking_audience_type
     )
INSERT INTO tickets (reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at, owner_user_id, gift_status, booking_channel, booking_audience_type, delivery_method, payment_request_id, user_id, game_id, seat_id, created_at, updated_at)
SELECT p.reservation_id, p.id, 'sim_tk_multi_' || ROW_NUMBER() OVER (ORDER BY p.id), 'sim_nonce_multi_' || ROW_NUMBER() OVER (ORDER BY p.id), 'ISSUED', NOW() - INTERVAL '12 hours', r.user_id, 'NONE', p.booking_channel, p.booking_audience_type, 'MOBILE_QR', p.payment_request_id, r.user_id, r.game_id, r.seat_id, NOW() - INTERVAL '12 hours', NOW() - INTERVAL '12 hours'
FROM p JOIN r ON r.id = p.reservation_id;

-- Cancelled/refunded booking.
WITH u AS (SELECT id FROM users WHERE email = 'sim-user@example.com'),
     g AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'),
     s AS (SELECT id, price FROM seats WHERE game_id = (SELECT id FROM g) AND section = 'SIM-R' AND row_label = 'A' AND seat_number = 4),
     r AS (
       INSERT INTO reservations (user_id, game_id, seat_id, status, confirmed_at, cancelled_at, booking_channel, booking_audience_type, price_snapshot, base_price_snapshot, discount_amount_snapshot, promotion_discount_amount_snapshot, ticket_type, delivery_method, created_at, updated_at)
       SELECT u.id, g.id, s.id, 'CANCELLED', NOW() - INTERVAL '2 days', NOW() - INTERVAL '3 hours', 'ONLINE', 'GENERAL', s.price, s.price, 0, 0, 'ADULT', 'MOBILE_QR', NOW() - INTERVAL '2 days', NOW() - INTERVAL '3 hours'
       FROM u, g, s
       RETURNING id, user_id, game_id, seat_id, price_snapshot, booking_channel, booking_audience_type
     ),
     p AS (
       INSERT INTO payments (reservation_id, payment_request_id, idempotency_key, amount, status, requested_at, responded_at, fail_reason, booking_channel, booking_audience_type, provider_code, payment_method_type, cash_receipt_requested, tax_invoice_requested, game_id, seat_id, user_id, created_at, updated_at)
       SELECT r.id, 'sim_pay_refund_1', 'sim_idem_refund_1', r.price_snapshot, 'CANCELLED', NOW() - INTERVAL '2 days', NOW() - INTERVAL '3 hours', 'Simulation refund complete', r.booking_channel, r.booking_audience_type, 'TICKET_WAR_SANDBOX', 'CARD', FALSE, FALSE, r.game_id, r.seat_id, r.user_id, NOW() - INTERVAL '2 days', NOW() - INTERVAL '3 hours'
       FROM r
       RETURNING id, reservation_id, payment_request_id, booking_channel, booking_audience_type
     )
INSERT INTO tickets (reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at, cancelled_at, owner_user_id, gift_status, booking_channel, booking_audience_type, delivery_method, payment_request_id, user_id, game_id, seat_id, created_at, updated_at)
SELECT p.reservation_id, p.id, 'sim_tk_refund_1', 'sim_nonce_refund_1', 'CANCELLED', NOW() - INTERVAL '2 days', NOW() - INTERVAL '3 hours', r.user_id, 'NONE', p.booking_channel, p.booking_audience_type, 'MOBILE_QR', p.payment_request_id, r.user_id, r.game_id, r.seat_id, NOW() - INTERVAL '2 days', NOW() - INTERVAL '3 hours'
FROM p JOIN r ON r.id = p.reservation_id;

-- Special booking channels: season ticket, invitation, box office, group booking.
WITH scenario AS (
  SELECT * FROM (VALUES
    ('sim-user@example.com', 'SIM-S', 'B', 1, 'SEASON_TICKET', 'SEASON_TICKET_HOLDER', 'sim_pay_season_1', 'sim_idem_season_1', 'sim_tk_season_1', 'sim_nonce_season_1', 0),
    ('sim-user@example.com', 'SIM-S', 'B', 2, 'INVITATION', 'INVITATION_GUEST', 'sim_pay_invitation_1', 'sim_idem_invitation_1', 'sim_tk_invitation_1', 'sim_nonce_invitation_1', 0),
    ('sim-user@example.com', 'SIM-S', 'B', 3, 'BOX_OFFICE', 'GENERAL', 'sim_pay_box_1', 'sim_idem_box_1', 'sim_tk_box_1', 'sim_nonce_box_1', NULL),
    ('sim-user@example.com', 'SIM-S', 'B', 4, 'GROUP_BOOKING', 'GROUP_BOOKING_MANAGER', 'sim_pay_group_1', 'sim_idem_group_1', 'sim_tk_group_1', 'sim_nonce_group_1', NULL)
  ) AS v(email, section, row_label, seat_number, channel, audience_type, payment_request_id, idempotency_key, ticket_number, qr_nonce, amount_override)
), g AS (
  SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
), reservation_rows AS (
  INSERT INTO reservations (user_id, game_id, seat_id, status, confirmed_at, booking_channel, booking_audience_type, price_snapshot, base_price_snapshot, discount_amount_snapshot, promotion_discount_amount_snapshot, ticket_type, delivery_method, created_at, updated_at)
  SELECT u.id, g.id, s.id, 'CONFIRMED', NOW() - INTERVAL '6 hours', scenario.channel, scenario.audience_type, s.price, s.price, 0, 0, 'ADULT', CASE WHEN scenario.channel = 'BOX_OFFICE' THEN 'BOX_OFFICE_PAPER' ELSE 'MOBILE_QR' END, NOW() - INTERVAL '6 hours', NOW() - INTERVAL '6 hours'
  FROM scenario
  JOIN users u ON u.email = scenario.email
  CROSS JOIN g
  JOIN seats s ON s.game_id = g.id AND s.section = scenario.section AND s.row_label = scenario.row_label AND s.seat_number = scenario.seat_number
  RETURNING id, user_id, game_id, seat_id, booking_channel, booking_audience_type, price_snapshot, delivery_method
), payment_rows AS (
  INSERT INTO payments (reservation_id, payment_request_id, idempotency_key, amount, status, requested_at, responded_at, booking_channel, booking_audience_type, provider_code, payment_method_type, cash_receipt_requested, tax_invoice_requested, game_id, seat_id, user_id, created_at, updated_at)
  SELECT r.id, scenario.payment_request_id, scenario.idempotency_key, COALESCE(scenario.amount_override, r.price_snapshot), 'SUCCESS', NOW() - INTERVAL '6 hours', NOW() - INTERVAL '6 hours', r.booking_channel, r.booking_audience_type, 'TICKET_WAR_SANDBOX', 'CARD', FALSE, FALSE, r.game_id, r.seat_id, r.user_id, NOW() - INTERVAL '6 hours', NOW() - INTERVAL '6 hours'
  FROM reservation_rows r
  JOIN seats s ON s.id = r.seat_id
  JOIN scenario ON scenario.section = s.section AND scenario.row_label = s.row_label AND scenario.seat_number = s.seat_number
  RETURNING id, reservation_id, payment_request_id, booking_channel, booking_audience_type
)
INSERT INTO tickets (reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at, owner_user_id, gift_status, booking_channel, booking_audience_type, delivery_method, payment_request_id, user_id, game_id, seat_id, created_at, updated_at)
SELECT p.reservation_id, p.id, scenario.ticket_number, scenario.qr_nonce, 'ISSUED', NOW() - INTERVAL '6 hours', r.user_id, 'NONE', p.booking_channel, p.booking_audience_type, r.delivery_method, p.payment_request_id, r.user_id, r.game_id, r.seat_id, NOW() - INTERVAL '6 hours', NOW() - INTERVAL '6 hours'
FROM payment_rows p
JOIN reservation_rows r ON r.id = p.reservation_id
JOIN seats s ON s.id = r.seat_id
JOIN scenario ON scenario.section = s.section AND scenario.row_label = s.row_label AND scenario.seat_number = s.seat_number;

-- Gift pending and gift accepted tickets.
WITH scenario AS (
  SELECT * FROM (VALUES
    (5, 'sim_tk_gift_pending_1', 'sim_nonce_gift_pending_1', 'PENDING', NULL::TIMESTAMPTZ, NOW() + INTERVAL '24 hours', 'sim_pay_gift_pending_1', 'sim_idem_gift_pending_1'),
    (6, 'sim_tk_gift_accepted_1', 'sim_nonce_gift_accepted_1', 'ACCEPTED', NOW() - INTERVAL '2 hours', NULL::TIMESTAMPTZ, 'sim_pay_gift_accepted_1', 'sim_idem_gift_accepted_1')
  ) AS v(seat_number, ticket_number, qr_nonce, gift_status, gift_responded_at, gift_expires_at, payment_request_id, idempotency_key)
), g AS (
  SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
), sender AS (SELECT id FROM users WHERE email = 'sim-user@example.com'),
   recipient AS (SELECT id FROM users WHERE email = 'sim-gift-recipient@example.com'),
   reservation_rows AS (
     INSERT INTO reservations (user_id, game_id, seat_id, status, confirmed_at, booking_channel, booking_audience_type, price_snapshot, base_price_snapshot, discount_amount_snapshot, promotion_discount_amount_snapshot, ticket_type, delivery_method, created_at, updated_at)
     SELECT sender.id, g.id, s.id, 'CONFIRMED', NOW() - INTERVAL '5 hours', 'ONLINE', 'GENERAL', s.price, s.price, 0, 0, 'ADULT', 'MOBILE_QR', NOW() - INTERVAL '5 hours', NOW() - INTERVAL '5 hours'
     FROM scenario
     CROSS JOIN sender
     CROSS JOIN g
     JOIN seats s ON s.game_id = g.id AND s.section = 'SIM-S' AND s.row_label = 'B' AND s.seat_number = scenario.seat_number
     RETURNING id, user_id, game_id, seat_id, price_snapshot, booking_channel, booking_audience_type
   ), payment_rows AS (
     INSERT INTO payments (reservation_id, payment_request_id, idempotency_key, amount, status, requested_at, responded_at, booking_channel, booking_audience_type, provider_code, payment_method_type, cash_receipt_requested, tax_invoice_requested, game_id, seat_id, user_id, created_at, updated_at)
     SELECT r.id, scenario.payment_request_id, scenario.idempotency_key, r.price_snapshot, 'SUCCESS', NOW() - INTERVAL '5 hours', NOW() - INTERVAL '5 hours', r.booking_channel, r.booking_audience_type, 'TICKET_WAR_SANDBOX', 'CARD', FALSE, FALSE, r.game_id, r.seat_id, r.user_id, NOW() - INTERVAL '5 hours', NOW() - INTERVAL '5 hours'
     FROM reservation_rows r
     JOIN seats s ON s.id = r.seat_id
     JOIN scenario ON scenario.seat_number = s.seat_number
     RETURNING id, reservation_id, payment_request_id, booking_channel, booking_audience_type
   )
INSERT INTO tickets (reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at, owner_user_id, gifted_from_user_id, gifted_to_user_id, gift_status, gift_requested_at, gift_responded_at, gift_expires_at, gifted_at, gift_message, booking_channel, booking_audience_type, delivery_method, payment_request_id, user_id, game_id, seat_id, created_at, updated_at)
SELECT p.reservation_id, p.id, scenario.ticket_number, scenario.qr_nonce, 'ISSUED', NOW() - INTERVAL '5 hours', CASE WHEN scenario.gift_status = 'ACCEPTED' THEN recipient.id ELSE r.user_id END, sender.id, recipient.id, scenario.gift_status, NOW() - INTERVAL '4 hours', scenario.gift_responded_at, scenario.gift_expires_at, scenario.gift_responded_at, 'Simulation gift flow', p.booking_channel, p.booking_audience_type, 'MOBILE_QR', p.payment_request_id, r.user_id, r.game_id, r.seat_id, NOW() - INTERVAL '5 hours', NOW() - INTERVAL '2 hours'
FROM payment_rows p
JOIN reservation_rows r ON r.id = p.reservation_id
JOIN seats s ON s.id = r.seat_id
JOIN scenario ON scenario.seat_number = s.seat_number
CROSS JOIN sender
CROSS JOIN recipient;

-- Checked-in ticket.
WITH u AS (SELECT id FROM users WHERE email = 'sim-user@example.com'),
     gate AS (SELECT id FROM users WHERE email = 'sim-gate@example.com'),
     g AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'),
     s AS (SELECT id, price FROM seats WHERE game_id = (SELECT id FROM g) AND section = 'SIM-S' AND row_label = 'B' AND seat_number = 7),
     r AS (
       INSERT INTO reservations (user_id, game_id, seat_id, status, confirmed_at, booking_channel, booking_audience_type, price_snapshot, base_price_snapshot, discount_amount_snapshot, promotion_discount_amount_snapshot, ticket_type, delivery_method, created_at, updated_at)
       SELECT u.id, g.id, s.id, 'CONFIRMED', NOW() - INTERVAL '8 hours', 'ONLINE', 'GENERAL', s.price, s.price, 0, 0, 'ADULT', 'MOBILE_QR', NOW() - INTERVAL '8 hours', NOW() - INTERVAL '1 hour'
       FROM u, g, s
       RETURNING id, user_id, game_id, seat_id, price_snapshot, booking_channel, booking_audience_type
     ),
     p AS (
       INSERT INTO payments (reservation_id, payment_request_id, idempotency_key, amount, status, requested_at, responded_at, booking_channel, booking_audience_type, provider_code, payment_method_type, cash_receipt_requested, tax_invoice_requested, game_id, seat_id, user_id, created_at, updated_at)
       SELECT r.id, 'sim_pay_checkin_1', 'sim_idem_checkin_1', r.price_snapshot, 'SUCCESS', NOW() - INTERVAL '8 hours', NOW() - INTERVAL '8 hours', r.booking_channel, r.booking_audience_type, 'TICKET_WAR_SANDBOX', 'CARD', FALSE, FALSE, r.game_id, r.seat_id, r.user_id, NOW() - INTERVAL '8 hours', NOW() - INTERVAL '8 hours'
       FROM r
       RETURNING id, reservation_id, payment_request_id, booking_channel, booking_audience_type
     )
INSERT INTO tickets (reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at, checked_in_at, checked_in_gate, checked_in_by_admin_id, owner_user_id, gift_status, booking_channel, booking_audience_type, delivery_method, payment_request_id, user_id, game_id, seat_id, created_at, updated_at)
SELECT p.reservation_id, p.id, 'sim_tk_checkin_1', 'sim_nonce_checkin_1', 'CHECKED_IN', NOW() - INTERVAL '8 hours', NOW() - INTERVAL '1 hour', 'GATE-A', gate.id, r.user_id, 'NONE', p.booking_channel, p.booking_audience_type, 'MOBILE_QR', p.payment_request_id, r.user_id, r.game_id, r.seat_id, NOW() - INTERVAL '8 hours', NOW() - INTERVAL '1 hour'
FROM p JOIN r ON r.id = p.reservation_id CROSS JOIN gate;

-- Active admin hold without payment/ticket.
WITH u AS (SELECT id FROM users WHERE email = 'sim-ops@example.com'),
     g AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'),
     s AS (SELECT id, price FROM seats WHERE game_id = (SELECT id FROM g) AND section = 'SIM-A' AND row_label = 'C' AND seat_number = 1)
INSERT INTO reservations (user_id, game_id, seat_id, status, hold_expires_at, booking_channel, booking_audience_type, price_snapshot, base_price_snapshot, discount_amount_snapshot, promotion_discount_amount_snapshot, ticket_type, delivery_method, created_at, updated_at)
SELECT u.id, g.id, s.id, 'HOLDING', NOW() + INTERVAL '30 minutes', 'ADMIN_HOLD', 'GENERAL', s.price, s.price, 0, 0, 'ADULT', 'MOBILE_QR', NOW(), NOW()
FROM u, g, s;

-- Resale waitlist and offer.
WITH resale_user AS (SELECT id FROM users WHERE email = 'sim-resale-user@example.com'),
     g AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'),
     s AS (SELECT id FROM seats WHERE game_id = (SELECT id FROM g) AND section = 'SIM-A' AND row_label = 'C' AND seat_number = 2),
     w AS (
       INSERT INTO resale_waitlist_entries (user_id, game_id, seat_id, status, created_at, updated_at)
       SELECT resale_user.id, g.id, s.id, 'OFFERED', NOW() - INTERVAL '10 minutes', NOW() - INTERVAL '5 minutes'
       FROM resale_user, g, s
       RETURNING id, user_id, game_id, seat_id
     )
INSERT INTO resale_offers (waitlist_entry_id, user_id, game_id, seat_id, status, offered_at, expires_at, created_at, updated_at)
SELECT w.id, w.user_id, w.game_id, w.seat_id, 'OFFERED', NOW() - INTERVAL '5 minutes', NOW() + INTERVAL '2 hours', NOW() - INTERVAL '5 minutes', NOW() - INTERVAL '5 minutes'
FROM w;

UPDATE seats s
SET status = CASE
    WHEN EXISTS (
      SELECT 1
      FROM reservations r
      WHERE r.seat_id = s.id
        AND r.status = 'HOLDING'
        AND r.booking_channel = 'ADMIN_HOLD'
    ) THEN 'ADMIN_HELD'
    WHEN EXISTS (
      SELECT 1
      FROM reservations r
      WHERE r.seat_id = s.id
        AND r.status = 'HOLDING'
    ) THEN 'HELD'
    WHEN EXISTS (
      SELECT 1
      FROM reservations r
      WHERE r.seat_id = s.id
        AND r.status IN ('PAYMENT_PENDING', 'CONFIRMED')
    ) THEN 'BOOKED'
    ELSE 'AVAILABLE'
  END,
  updated_at = NOW()
WHERE s.game_id = (
  SELECT id
  FROM games
  WHERE home_team = 'LG 트윈스'
    AND away_team = '두산 베어스'
    AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'
);

WITH u AS (SELECT id FROM users WHERE email = 'sim-user@example.com'),
     recipient AS (SELECT id FROM users WHERE email = 'sim-gift-recipient@example.com'),
     resale_user AS (SELECT id FROM users WHERE email = 'sim-resale-user@example.com'),
     game_row AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario'),
     resale_offer AS (
       SELECT ro.id
       FROM resale_offers ro
       JOIN resale_user ON resale_user.id = ro.user_id
       ORDER BY ro.id DESC
       LIMIT 1
     )
INSERT INTO user_notifications (user_id, type, title, body, target_type, target_id, dedupe_key, read, created_at)
SELECT u.id, 'PAYMENT_SUCCESS', 'Booking completed', 'LG Twins booking has been completed.', 'TICKET', 'sim_tk_online_1', 'sim_payment_success_1', FALSE, NOW() - INTERVAL '1 day' FROM u
UNION ALL
SELECT u.id, 'REFUND_COMPLETED', 'Refund completed', 'The cancelled booking has been refunded.', 'PAYMENT', 'sim_pay_refund_1', 'sim_refund_complete_1', FALSE, NOW() - INTERVAL '3 hours' FROM u
UNION ALL
SELECT u.id, 'GAME_POSTPONED', 'Game schedule changed', 'Simulation game schedule change notice.', 'GAME', game_row.id::TEXT, 'sim_game_postponed_1', FALSE, NOW() - INTERVAL '2 hours' FROM u, game_row
UNION ALL
SELECT recipient.id, 'TICKET_GIFT_REQUESTED', 'Ticket gift received', 'Simulation gift flow ticket gift has arrived.', 'TICKET', 'sim_tk_gift_pending_1', 'sim_gift_requested_1', FALSE, NOW() - INTERVAL '4 hours' FROM recipient
UNION ALL
SELECT resale_user.id, 'RESALE_OFFERED', 'Resale offer received', 'Accept the resale offer within 2 hours.', 'RESALE_OFFER', resale_offer.id::TEXT, 'sim_resale_offered_1', FALSE, NOW() - INTERVAL '5 minutes' FROM resale_user, resale_offer;

WITH ops AS (SELECT id FROM users WHERE email = 'sim-ops@example.com'),
     policy AS (SELECT id FROM users WHERE email = 'sim-policy@example.com'),
     seat_admin AS (SELECT id FROM users WHERE email = 'sim-seat@example.com'),
     game_row AS (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario')
INSERT INTO admin_audit_logs (actor_id, actor_role, action, target_type, target_id, reason, trace_id, channel, scope_type, scope_id, created_at)
SELECT ops.id, 'OPS_ADMIN', 'FORCE_RELEASE_SIMULATION', 'RESERVATION', 'sim_admin_hold', 'Simulation force release check item', 'sim-trace-force-release', 'ADMIN_HOLD', 'GAME', game_row.id::TEXT, NOW() - INTERVAL '1 hour' FROM ops, game_row
UNION ALL
SELECT policy.id, 'POLICY_ADMIN', 'POLICY_UPDATE_SIMULATION', 'RESERVATION_POLICY', 'sim_policy', 'Simulation policy audit item', 'sim-trace-policy', 'ONLINE', 'STADIUM', '잠실 야구장', NOW() - INTERVAL '30 minutes' FROM policy
UNION ALL
SELECT seat_admin.id, 'SEAT_ADMIN', 'SEAT_TEMPLATE_GENERATE_SIMULATION', 'SEAT_TEMPLATE', 'sim_template', 'Simulation seat template audit item', 'sim-trace-seat-template', 'ONLINE', 'GAME', game_row.id::TEXT, NOW() - INTERVAL '20 minutes' FROM seat_admin, game_row;

COMMIT;

SELECT 'simulation seed complete' AS result,
       (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario') AS simulation_game_id,
       (SELECT COUNT(*) FROM seats WHERE game_id = (SELECT id FROM games WHERE home_team = 'LG 트윈스' AND away_team = '두산 베어스' AND stadium_name = '잠실 야구장' AND status_reason = 'Local operations validation scenario')) AS simulation_seat_count,
       (SELECT COUNT(*) FROM tickets WHERE ticket_number LIKE 'sim_tk_%') AS simulation_ticket_count;
