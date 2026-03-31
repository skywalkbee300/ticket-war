CREATE TABLE IF NOT EXISTS games (
  id BIGSERIAL PRIMARY KEY,
  home_team VARCHAR(100) NOT NULL,
  away_team VARCHAR(100) NOT NULL,
  starts_at TIMESTAMPTZ NOT NULL,
  stadium_name VARCHAR(120) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS seats (
  id BIGSERIAL PRIMARY KEY,
  game_id BIGINT NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  section VARCHAR(30) NOT NULL,
  row_label VARCHAR(20) NOT NULL,
  seat_number INT NOT NULL,
  grade VARCHAR(30) NOT NULL,
  price INT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
  version BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (game_id, section, row_label, seat_number)
);

CREATE TABLE IF NOT EXISTS reservations (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  game_id BIGINT NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  seat_id BIGINT NOT NULL REFERENCES seats(id) ON DELETE CASCADE,
  status VARCHAR(30) NOT NULL,
  hold_expires_at TIMESTAMPTZ NULL,
  confirmed_at TIMESTAMPTZ NULL,
  cancelled_at TIMESTAMPTZ NULL,
  failure_reason TEXT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS payments (
  id BIGSERIAL PRIMARY KEY,
  reservation_id BIGINT NOT NULL REFERENCES reservations(id) ON DELETE CASCADE,
  payment_request_id VARCHAR(100) NOT NULL,
  idempotency_key VARCHAR(120) NOT NULL,
  amount INT NOT NULL,
  status VARCHAR(30) NOT NULL,
  requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  responded_at TIMESTAMPTZ NULL,
  fail_reason TEXT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (payment_request_id),
  UNIQUE (idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_seats_game_status ON seats(game_id, status);
CREATE INDEX IF NOT EXISTS idx_reservations_seat_status ON reservations(seat_id, status);
CREATE INDEX IF NOT EXISTS idx_reservations_hold_exp ON reservations(hold_expires_at);
