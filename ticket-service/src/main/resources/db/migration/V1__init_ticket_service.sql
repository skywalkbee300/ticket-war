CREATE TABLE IF NOT EXISTS tickets (
  id BIGSERIAL PRIMARY KEY,
  reservation_id BIGINT NOT NULL UNIQUE,
  payment_id BIGINT NOT NULL UNIQUE,
  payment_request_id VARCHAR(120) NOT NULL UNIQUE,
  ticket_number VARCHAR(80) NOT NULL UNIQUE,
  qr_nonce VARCHAR(120) NOT NULL,
  status VARCHAR(30) NOT NULL,
  user_id BIGINT NOT NULL,
  owner_user_id BIGINT NULL,
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  delivery_method VARCHAR(30) NOT NULL,
  booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  booking_audience_type VARCHAR(30) NOT NULL DEFAULT 'GENERAL',
  issued_at TIMESTAMPTZ NOT NULL,
  checked_in_at TIMESTAMPTZ NULL,
  checked_in_gate VARCHAR(80) NULL,
  checked_in_by_admin_id BIGINT NULL,
  cancelled_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_tickets_status ON tickets(status);
CREATE INDEX IF NOT EXISTS idx_tickets_user_id ON tickets(user_id);
CREATE INDEX IF NOT EXISTS idx_tickets_game_id ON tickets(game_id);

CREATE TABLE IF NOT EXISTS ticket_domain_event_outbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL UNIQUE,
  event_type VARCHAR(120) NOT NULL,
  event_version INTEGER NOT NULL DEFAULT 1,
  ticket_number VARCHAR(80) NOT NULL,
  dedupe_key VARCHAR(180) NOT NULL UNIQUE,
  payload_json TEXT NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  attempt_count INTEGER NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMPTZ NULL,
  last_error TEXT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  processed_at TIMESTAMPTZ NULL
);

CREATE INDEX IF NOT EXISTS idx_ticket_domain_event_outbox_status_retry
  ON ticket_domain_event_outbox(status, next_retry_at, id);

CREATE TABLE IF NOT EXISTS domain_event_consumer_inbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL,
  event_type VARCHAR(120) NOT NULL,
  event_version INTEGER NOT NULL DEFAULT 1,
  dedupe_key VARCHAR(220) NULL,
  consumer_name VARCHAR(120) NOT NULL,
  status VARCHAR(30) NOT NULL,
  last_error VARCHAR(500) NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  processed_at TIMESTAMPTZ NULL,
  UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_domain_event_consumer_inbox_consumer_status
  ON domain_event_consumer_inbox(consumer_name, status, updated_at);

CREATE TABLE IF NOT EXISTS domain_event_failed_events (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL,
  event_type VARCHAR(120) NOT NULL,
  event_version INTEGER NOT NULL DEFAULT 1,
  aggregate_type VARCHAR(80) NULL,
  aggregate_id VARCHAR(160) NULL,
  dedupe_key VARCHAR(220) NULL,
  consumer_name VARCHAR(120) NOT NULL,
  status VARCHAR(30) NOT NULL,
  trace_id VARCHAR(120) NULL,
  payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  raw_message TEXT NOT NULL,
  error_message VARCHAR(1000) NULL,
  failure_count INTEGER NOT NULL DEFAULT 1,
  retry_count INTEGER NOT NULL DEFAULT 0,
  last_failed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  last_retried_at TIMESTAMPTZ NULL,
  resolved_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_domain_event_failed_events_consumer_status
  ON domain_event_failed_events(consumer_name, status, updated_at DESC);

