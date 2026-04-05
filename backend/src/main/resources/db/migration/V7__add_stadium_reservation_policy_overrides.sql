CREATE TABLE IF NOT EXISTS stadium_reservation_policies (
  id BIGSERIAL PRIMARY KEY,
  stadium_name VARCHAR(120) NOT NULL UNIQUE,
  max_tickets_per_user_per_game INT NOT NULL CHECK (max_tickets_per_user_per_game > 0),
  open_minutes_before_game BIGINT NOT NULL CHECK (open_minutes_before_game >= 0),
  close_minutes_before_game BIGINT NOT NULL CHECK (close_minutes_before_game >= 0),
  cancellation_deadline_minutes_before_game BIGINT NOT NULL CHECK (cancellation_deadline_minutes_before_game >= 0),
  updated_by BIGINT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CHECK (open_minutes_before_game > close_minutes_before_game)
);

CREATE INDEX IF NOT EXISTS idx_stadium_reservation_policies_stadium_name
  ON stadium_reservation_policies (stadium_name);
