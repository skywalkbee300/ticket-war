CREATE SEQUENCE IF NOT EXISTS reservation_id_seq;

ALTER TABLE reservations
  ALTER COLUMN id SET DEFAULT nextval('reservation_id_seq');

SELECT setval(
  'reservation_id_seq',
  GREATEST(COALESCE((SELECT MAX(id) FROM reservations), 0) + 1, 1),
  FALSE
);

CREATE TABLE IF NOT EXISTS reservation_seat_catalog (
  seat_id BIGINT PRIMARY KEY,
  game_id BIGINT NOT NULL,
  status VARCHAR(30) NOT NULL,
  price INTEGER NOT NULL,
  booking_open_at TIMESTAMPTZ NULL,
  booking_close_at TIMESTAMPTZ NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reservation_seat_catalog_game_status
  ON reservation_seat_catalog(game_id, status);

CREATE INDEX IF NOT EXISTS idx_reservations_user_active_hold
  ON reservations(user_id, status, hold_expires_at);
