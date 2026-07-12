CREATE TABLE IF NOT EXISTS reservation_seat_inventory (
  seat_id BIGINT PRIMARY KEY,
  status VARCHAR(30) NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS reservations (
  id BIGINT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  status VARCHAR(30) NOT NULL,
  hold_expires_at TIMESTAMPTZ NULL,
  confirmed_at TIMESTAMPTZ NULL,
  cancelled_at TIMESTAMPTZ NULL,
  failure_reason VARCHAR(500) NULL,
  booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  booking_audience_type VARCHAR(30) NOT NULL DEFAULT 'GENERAL',
  price_snapshot INTEGER NULL,
  ticket_type VARCHAR(30) NOT NULL DEFAULT 'ADULT',
  delivery_method VARCHAR(30) NOT NULL DEFAULT 'MOBILE_QR',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reservations_seat_status ON reservations(seat_id, status);
CREATE INDEX IF NOT EXISTS idx_reservations_hold_expires_at ON reservations(hold_expires_at);

CREATE TABLE IF NOT EXISTS reservation_domain_event_outbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL UNIQUE,
  event_type VARCHAR(120) NOT NULL,
  event_version INTEGER NOT NULL DEFAULT 1,
  reservation_id BIGINT NOT NULL,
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

CREATE INDEX IF NOT EXISTS idx_reservation_domain_event_outbox_status_retry
  ON reservation_domain_event_outbox(status, next_retry_at, id);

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

