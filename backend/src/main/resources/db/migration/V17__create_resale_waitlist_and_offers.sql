CREATE TABLE IF NOT EXISTS resale_waitlist_entries (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  game_id BIGINT NOT NULL REFERENCES games(id),
  seat_id BIGINT NULL REFERENCES seats(id),
  status VARCHAR(30) NOT NULL,
  canceled_at TIMESTAMPTZ NULL,
  fulfilled_at TIMESTAMPTZ NULL,
  expired_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS resale_offers (
  id BIGSERIAL PRIMARY KEY,
  waitlist_entry_id BIGINT NOT NULL REFERENCES resale_waitlist_entries(id),
  user_id BIGINT NOT NULL,
  game_id BIGINT NOT NULL REFERENCES games(id),
  seat_id BIGINT NOT NULL REFERENCES seats(id),
  reservation_id BIGINT NULL REFERENCES reservations(id),
  status VARCHAR(30) NOT NULL,
  offered_at TIMESTAMPTZ NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  responded_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_resale_waitlist_active_scope
  ON resale_waitlist_entries(user_id, game_id, COALESCE(seat_id, -1))
  WHERE status IN ('WAITING', 'OFFERED');

CREATE INDEX IF NOT EXISTS idx_resale_waitlist_user_created
  ON resale_waitlist_entries(user_id, id DESC);

CREATE INDEX IF NOT EXISTS idx_resale_waitlist_next
  ON resale_waitlist_entries(game_id, seat_id, status, id);

CREATE INDEX IF NOT EXISTS idx_resale_offers_entry
  ON resale_offers(waitlist_entry_id, id DESC);

CREATE INDEX IF NOT EXISTS idx_resale_offers_user_status
  ON resale_offers(user_id, status, expires_at);

CREATE INDEX IF NOT EXISTS idx_resale_offers_expiry
  ON resale_offers(status, expires_at);
