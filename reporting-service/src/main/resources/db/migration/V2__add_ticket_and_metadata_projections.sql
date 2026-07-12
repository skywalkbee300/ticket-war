ALTER TABLE reporting_seats
  ADD COLUMN IF NOT EXISTS metadata_updated_at TIMESTAMPTZ;

UPDATE reporting_seats
SET metadata_updated_at = updated_at
WHERE metadata_updated_at IS NULL;

ALTER TABLE reporting_seats
  ALTER COLUMN metadata_updated_at SET DEFAULT NOW(),
  ALTER COLUMN metadata_updated_at SET NOT NULL;

CREATE TABLE IF NOT EXISTS reporting_tickets (
  ticket_number VARCHAR(120) PRIMARY KEY,
  status VARCHAR(30) NOT NULL,
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  owner_user_id BIGINT NULL,
  delivery_method VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
  updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_reporting_tickets_game_status
  ON reporting_tickets(game_id, status);
