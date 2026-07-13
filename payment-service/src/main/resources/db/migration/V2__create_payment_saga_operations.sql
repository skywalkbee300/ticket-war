CREATE TABLE IF NOT EXISTS payment_sagas (
  id BIGSERIAL PRIMARY KEY,
  payment_request_id VARCHAR(120) NOT NULL UNIQUE,
  reservation_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  ticket_number VARCHAR(80) NULL,
  status VARCHAR(40) NOT NULL,
  current_step VARCHAR(40) NOT NULL,
  last_event_id VARCHAR(120) NULL,
  last_event_type VARCHAR(120) NULL,
  last_event_payload TEXT NULL,
  failure_service VARCHAR(80) NULL,
  failure_reason VARCHAR(1000) NULL,
  retry_count INTEGER NOT NULL DEFAULT 0,
  compensation_count INTEGER NOT NULL DEFAULT 0,
  started_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL,
  completed_at TIMESTAMPTZ NULL,
  compensated_at TIMESTAMPTZ NULL,
  CHECK (status IN (
    'WAITING_RESERVATION', 'WAITING_TICKET', 'COMPLETED',
    'COMPENSATING', 'COMPENSATED', 'MANUAL_REQUIRED'
  )),
  CHECK (retry_count >= 0 AND compensation_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_payment_sagas_status_updated
  ON payment_sagas(status, updated_at DESC);

CREATE TABLE IF NOT EXISTS payment_saga_events (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL UNIQUE,
  event_type VARCHAR(120) NOT NULL,
  payment_request_id VARCHAR(120) NULL,
  status VARCHAR(30) NOT NULL,
  payload_json TEXT NOT NULL,
  error_message VARCHAR(1000) NULL,
  received_at TIMESTAMPTZ NOT NULL,
  processed_at TIMESTAMPTZ NULL,
  updated_at TIMESTAMPTZ NOT NULL,
  CHECK (status IN ('PROCESSING', 'PROCESSED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_payment_saga_events_status_updated
  ON payment_saga_events(status, updated_at DESC);
