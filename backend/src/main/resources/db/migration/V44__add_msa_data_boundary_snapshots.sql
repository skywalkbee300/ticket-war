ALTER TABLE payments
  ADD COLUMN IF NOT EXISTS game_id BIGINT,
  ADD COLUMN IF NOT EXISTS seat_id BIGINT,
  ADD COLUMN IF NOT EXISTS user_id BIGINT;

UPDATE payments p
SET game_id = r.game_id,
    seat_id = r.seat_id,
    user_id = r.user_id
FROM reservations r
WHERE p.reservation_id = r.id
  AND (p.game_id IS NULL OR p.seat_id IS NULL OR p.user_id IS NULL);

ALTER TABLE payments
  ALTER COLUMN game_id SET NOT NULL,
  ALTER COLUMN seat_id SET NOT NULL,
  ALTER COLUMN user_id SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_payments_game_id ON payments(game_id);
CREATE INDEX IF NOT EXISTS idx_payments_user_id ON payments(user_id);

ALTER TABLE tickets
  ADD COLUMN IF NOT EXISTS payment_request_id VARCHAR(100),
  ADD COLUMN IF NOT EXISTS user_id BIGINT,
  ADD COLUMN IF NOT EXISTS game_id BIGINT,
  ADD COLUMN IF NOT EXISTS seat_id BIGINT;

UPDATE tickets t
SET user_id = r.user_id,
    game_id = r.game_id,
    seat_id = r.seat_id
FROM reservations r
WHERE t.reservation_id = r.id
  AND (
    t.user_id IS NULL
    OR t.game_id IS NULL
    OR t.seat_id IS NULL
  );

UPDATE tickets t
SET payment_request_id = p.payment_request_id
FROM payments p
WHERE t.payment_id = p.id
  AND t.payment_request_id IS NULL;

ALTER TABLE tickets
  ALTER COLUMN payment_request_id SET NOT NULL,
  ALTER COLUMN user_id SET NOT NULL,
  ALTER COLUMN game_id SET NOT NULL,
  ALTER COLUMN seat_id SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_tickets_payment_request_id ON tickets(payment_request_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_tickets_payment_request_id ON tickets(payment_request_id);
CREATE INDEX IF NOT EXISTS idx_tickets_game_id ON tickets(game_id);
CREATE INDEX IF NOT EXISTS idx_tickets_user_id ON tickets(user_id);
