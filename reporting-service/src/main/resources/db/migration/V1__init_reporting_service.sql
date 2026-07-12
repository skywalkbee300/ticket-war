CREATE TABLE IF NOT EXISTS reporting_games (
  game_id BIGINT PRIMARY KEY,
  home_team VARCHAR(120) NOT NULL,
  away_team VARCHAR(120) NOT NULL,
  stadium_name VARCHAR(160) NOT NULL,
  starts_at TIMESTAMPTZ NOT NULL,
  status VARCHAR(30) NOT NULL,
  open_minutes_before_game BIGINT NULL,
  close_minutes_before_game BIGINT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS reporting_seats (
  seat_id BIGINT PRIMARY KEY,
  game_id BIGINT NOT NULL,
  seat_grade VARCHAR(30) NOT NULL,
  status VARCHAR(30) NOT NULL,
  metadata_updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reporting_seats_game_id ON reporting_seats(game_id);

CREATE TABLE IF NOT EXISTS reporting_payments (
  payment_request_id VARCHAR(120) PRIMARY KEY,
  provider_transaction_id VARCHAR(120) NULL,
  status VARCHAR(30) NOT NULL,
  amount INTEGER NOT NULL,
  payment_method_type VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
  booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  seat_grade VARCHAR(30) NOT NULL DEFAULT 'B',
  occurred_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reporting_payments_game_status
  ON reporting_payments(game_id, status);

CREATE TABLE IF NOT EXISTS reporting_tickets (
  ticket_number VARCHAR(120) PRIMARY KEY,
  status VARCHAR(30) NOT NULL,
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  owner_user_id BIGINT NULL,
  delivery_method VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
  updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_reporting_tickets_game_status
  ON reporting_tickets(game_id, status);

CREATE TABLE IF NOT EXISTS reporting_operational_failures (
  source VARCHAR(80) PRIMARY KEY,
  failure_count BIGINT NOT NULL DEFAULT 0,
  pending_count BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS game_settlements (
  id BIGSERIAL PRIMARY KEY,
  game_id BIGINT NOT NULL UNIQUE,
  status VARCHAR(30) NOT NULL,
  validation_status VARCHAR(30) NOT NULL,
  blocking_issue_count INTEGER NOT NULL DEFAULT 0,
  warning_issue_count INTEGER NOT NULL DEFAULT 0,
  validation_message VARCHAR(500) NULL,
  closed_by BIGINT NULL,
  closed_at TIMESTAMPTZ NULL,
  reopened_by BIGINT NULL,
  reopened_at TIMESTAMPTZ NULL,
  reason VARCHAR(500) NULL,
  created_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS admin_audit_logs (
  id BIGSERIAL PRIMARY KEY,
  actor_id BIGINT NULL,
  actor_role VARCHAR(40) NOT NULL,
  action VARCHAR(80) NOT NULL,
  target_type VARCHAR(50) NOT NULL,
  target_id VARCHAR(120) NOT NULL,
  reason TEXT NULL,
  trace_id VARCHAR(80) NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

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
