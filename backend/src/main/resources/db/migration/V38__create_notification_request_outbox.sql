CREATE TABLE notification_request_outbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(80) NOT NULL UNIQUE,
  event_type VARCHAR(80) NOT NULL,
  event_version INTEGER NOT NULL,
  source_type VARCHAR(80) NOT NULL,
  source_id VARCHAR(160) NOT NULL,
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

CREATE INDEX IF NOT EXISTS idx_notification_request_outbox_due
  ON notification_request_outbox(status, next_retry_at, created_at, id);

CREATE INDEX IF NOT EXISTS idx_notification_request_outbox_source
  ON notification_request_outbox(source_type, source_id, created_at DESC);
