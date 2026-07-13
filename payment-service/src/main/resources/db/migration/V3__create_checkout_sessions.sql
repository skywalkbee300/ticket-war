CREATE TABLE IF NOT EXISTS payment_checkout_sessions (
  jti VARCHAR(80) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  game_id BIGINT NOT NULL,
  payment_request_ids TEXT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  expires_at TIMESTAMPTZ NOT NULL,
  consumed_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_payment_checkout_sessions_status_expires
  ON payment_checkout_sessions(status, expires_at);
