CREATE TABLE payment_domain_event_outbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(80) NOT NULL UNIQUE,
  event_type VARCHAR(100) NOT NULL,
  event_version INTEGER NOT NULL,
  payment_request_id VARCHAR(120) NOT NULL,
  dedupe_key VARCHAR(220) NOT NULL UNIQUE,
  payload_json TEXT NOT NULL,
  status VARCHAR(30) NOT NULL,
  attempt_count INTEGER NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMPTZ NULL,
  last_error VARCHAR(500) NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  processed_at TIMESTAMPTZ NULL
);

CREATE INDEX IF NOT EXISTS idx_payment_domain_event_outbox_due
  ON payment_domain_event_outbox(status, next_retry_at, created_at, id);

CREATE INDEX IF NOT EXISTS idx_payment_domain_event_outbox_payment
  ON payment_domain_event_outbox(payment_request_id, created_at DESC);
