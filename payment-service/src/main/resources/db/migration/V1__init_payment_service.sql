CREATE TABLE IF NOT EXISTS payments (
  id BIGINT PRIMARY KEY,
  reservation_id BIGINT NOT NULL,
  payment_request_id VARCHAR(120) NOT NULL UNIQUE,
  idempotency_key VARCHAR(160) NULL UNIQUE,
  game_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  amount INTEGER NOT NULL,
  status VARCHAR(30) NOT NULL,
  fail_reason VARCHAR(500) NULL,
  provider_code VARCHAR(50) NOT NULL DEFAULT 'TICKET_WAR_SANDBOX',
  provider_transaction_id VARCHAR(120) NULL,
  payment_method_type VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
  payment_method_label VARCHAR(80) NULL,
  receipt_number VARCHAR(80) NULL,
  supply_amount INTEGER NULL,
  vat_amount INTEGER NULL,
  cash_receipt_requested BOOLEAN NOT NULL DEFAULT FALSE,
  tax_invoice_requested BOOLEAN NOT NULL DEFAULT FALSE,
  booking_channel VARCHAR(30) NOT NULL DEFAULT 'ONLINE',
  booking_audience_type VARCHAR(30) NOT NULL DEFAULT 'GENERAL',
  requested_at TIMESTAMPTZ NOT NULL,
  responded_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_payments_reservation_id ON payments(reservation_id);
CREATE INDEX IF NOT EXISTS idx_payments_game_id ON payments(game_id);
CREATE INDEX IF NOT EXISTS idx_payments_user_id ON payments(user_id);
CREATE INDEX IF NOT EXISTS idx_payments_provider_transaction_id
  ON payments(provider_transaction_id);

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

CREATE TABLE IF NOT EXISTS payment_domain_event_outbox (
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

