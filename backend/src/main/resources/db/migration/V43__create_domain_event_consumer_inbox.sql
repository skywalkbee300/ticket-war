CREATE TABLE IF NOT EXISTS domain_event_consumer_inbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL,
  event_type VARCHAR(120) NOT NULL,
  event_version INT NOT NULL DEFAULT 1,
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

CREATE INDEX IF NOT EXISTS idx_domain_event_consumer_inbox_dedupe
  ON domain_event_consumer_inbox(dedupe_key, consumer_name);
