CREATE TABLE IF NOT EXISTS promotion_codes (
  id BIGSERIAL PRIMARY KEY,
  code VARCHAR(60) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  game_id BIGINT NULL REFERENCES games(id) ON DELETE CASCADE,
  booking_channel VARCHAR(30) NULL,
  ticket_type VARCHAR(30) NULL,
  discount_type VARCHAR(30) NOT NULL,
  discount_value INT NOT NULL,
  starts_at TIMESTAMPTZ NULL,
  ends_at TIMESTAMPTZ NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP,
  updated_at TIMESTAMP,
  CONSTRAINT ck_promotion_codes_discount_non_negative CHECK (discount_value >= 0),
  CONSTRAINT ck_promotion_codes_percent_range
    CHECK (discount_type <> 'PERCENT' OR discount_value <= 100),
  CONSTRAINT ck_promotion_codes_window
    CHECK (starts_at IS NULL OR ends_at IS NULL OR starts_at < ends_at)
);

CREATE INDEX IF NOT EXISTS idx_promotion_codes_active_scope
  ON promotion_codes(active, game_id, booking_channel, ticket_type);

ALTER TABLE reservations
  ADD COLUMN IF NOT EXISTS promotion_code VARCHAR(60) NULL,
  ADD COLUMN IF NOT EXISTS promotion_discount_amount_snapshot INT NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS delivery_method VARCHAR(30) NOT NULL DEFAULT 'MOBILE_QR';

UPDATE reservations
SET delivery_method = 'BOX_OFFICE_PAPER'
WHERE booking_channel = 'BOX_OFFICE'
  AND delivery_method <> 'BOX_OFFICE_PAPER';

UPDATE reservations
SET delivery_method = 'MOBILE_QR'
WHERE booking_channel <> 'BOX_OFFICE'
  AND delivery_method = 'BOX_OFFICE_PAPER';

CREATE INDEX IF NOT EXISTS idx_reservations_user_promotion_status
  ON reservations(user_id, promotion_code, status);
