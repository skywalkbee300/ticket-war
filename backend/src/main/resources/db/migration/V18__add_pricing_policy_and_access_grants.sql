CREATE TABLE IF NOT EXISTS pricing_policies (
  id BIGSERIAL PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  game_id BIGINT NULL REFERENCES games(id) ON DELETE CASCADE,
  section VARCHAR(30) NULL,
  grade VARCHAR(30) NULL,
  booking_channel VARCHAR(30) NULL,
  ticket_type VARCHAR(30) NOT NULL DEFAULT 'ADULT',
  base_price_override INT NULL,
  discount_type VARCHAR(30) NOT NULL DEFAULT 'NONE',
  discount_value INT NOT NULL DEFAULT 0,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  priority INT NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT ck_pricing_policies_base_price_non_negative
    CHECK (base_price_override IS NULL OR base_price_override >= 0),
  CONSTRAINT ck_pricing_policies_discount_non_negative
    CHECK (discount_value >= 0),
  CONSTRAINT ck_pricing_policies_percent_range
    CHECK (discount_type <> 'PERCENT' OR discount_value <= 100)
);

CREATE INDEX IF NOT EXISTS idx_pricing_policies_active_scope
  ON pricing_policies(active, game_id, section, grade, booking_channel, ticket_type, priority DESC);

CREATE TABLE IF NOT EXISTS booking_access_grants (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  game_id BIGINT NULL REFERENCES games(id) ON DELETE CASCADE,
  audience_type VARCHAR(30) NOT NULL,
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at TIMESTAMPTZ NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT ck_booking_access_grants_window CHECK (starts_at < ends_at)
);

CREATE INDEX IF NOT EXISTS idx_booking_access_grants_user_active
  ON booking_access_grants(user_id, active, game_id, starts_at, ends_at);

ALTER TABLE reservations
  ADD COLUMN IF NOT EXISTS ticket_type VARCHAR(30) NOT NULL DEFAULT 'ADULT',
  ADD COLUMN IF NOT EXISTS base_price_snapshot INT NULL,
  ADD COLUMN IF NOT EXISTS discount_amount_snapshot INT NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS pricing_policy_name VARCHAR(120) NULL;

UPDATE reservations r
SET base_price_snapshot = COALESCE(r.base_price_snapshot, r.price_snapshot, s.price),
    discount_amount_snapshot = COALESCE(r.discount_amount_snapshot, 0),
    ticket_type = COALESCE(r.ticket_type, 'ADULT')
FROM seats s
WHERE r.seat_id = s.id;

ALTER TABLE reservations
  ALTER COLUMN base_price_snapshot SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_reservations_ticket_type
  ON reservations(ticket_type);
