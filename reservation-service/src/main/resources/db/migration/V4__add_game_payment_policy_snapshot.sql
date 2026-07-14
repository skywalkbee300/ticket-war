CREATE TABLE IF NOT EXISTS reservation_game_payment_policies (
  game_id BIGINT PRIMARY KEY,
  starts_at TIMESTAMPTZ NOT NULL,
  cancellation_deadline_minutes_before_game BIGINT NOT NULL DEFAULT 30,
  settlement_closed BOOLEAN NOT NULL DEFAULT FALSE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
