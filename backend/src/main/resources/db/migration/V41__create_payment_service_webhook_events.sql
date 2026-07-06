CREATE TABLE IF NOT EXISTS payment_service_webhook_events (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL UNIQUE,
  payment_request_id VARCHAR(120) NOT NULL,
  event_type VARCHAR(80) NOT NULL,
  status VARCHAR(30) NOT NULL,
  ignored_reason VARCHAR(120) NULL,
  last_error VARCHAR(500) NULL,
  received_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  processed_at TIMESTAMPTZ NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_payment_service_webhook_events_payment
  ON payment_service_webhook_events(payment_request_id, received_at DESC);

CREATE INDEX IF NOT EXISTS idx_payment_service_webhook_events_status
  ON payment_service_webhook_events(status, updated_at DESC);
