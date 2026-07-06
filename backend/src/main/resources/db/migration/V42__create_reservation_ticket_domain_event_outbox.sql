CREATE TABLE IF NOT EXISTS reservation_domain_event_outbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL,
  event_type VARCHAR(120) NOT NULL,
  event_version INT NOT NULL DEFAULT 1,
  reservation_id BIGINT NOT NULL,
  dedupe_key VARCHAR(180) NOT NULL,
  payload_json TEXT NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  attempt_count INT NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMPTZ NULL,
  last_error TEXT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (event_id),
  UNIQUE (dedupe_key)
);

CREATE INDEX IF NOT EXISTS idx_reservation_domain_event_outbox_status_retry
  ON reservation_domain_event_outbox(status, next_retry_at, id);

CREATE INDEX IF NOT EXISTS idx_reservation_domain_event_outbox_reservation
  ON reservation_domain_event_outbox(reservation_id, id DESC);

CREATE TABLE IF NOT EXISTS ticket_domain_event_outbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL,
  event_type VARCHAR(120) NOT NULL,
  event_version INT NOT NULL DEFAULT 1,
  ticket_number VARCHAR(80) NOT NULL,
  dedupe_key VARCHAR(180) NOT NULL,
  payload_json TEXT NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  attempt_count INT NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMPTZ NULL,
  last_error TEXT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (event_id),
  UNIQUE (dedupe_key)
);

CREATE INDEX IF NOT EXISTS idx_ticket_domain_event_outbox_status_retry
  ON ticket_domain_event_outbox(status, next_retry_at, id);

CREATE INDEX IF NOT EXISTS idx_ticket_domain_event_outbox_ticket
  ON ticket_domain_event_outbox(ticket_number, id DESC);
