CREATE TABLE reporting_projection_outbox (
  id BIGSERIAL PRIMARY KEY,
  projection_type VARCHAR(30) NOT NULL,
  aggregate_key VARCHAR(180) NOT NULL,
  payload_json TEXT NOT NULL,
  status VARCHAR(30) NOT NULL,
  attempt_count INTEGER NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMPTZ NULL,
  last_error VARCHAR(500) NULL,
  created_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL,
  processed_at TIMESTAMPTZ NULL
);

CREATE INDEX idx_reporting_projection_outbox_due
  ON reporting_projection_outbox(status, next_retry_at, created_at, id);
