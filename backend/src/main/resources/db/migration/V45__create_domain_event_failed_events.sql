CREATE TABLE IF NOT EXISTS domain_event_failed_events (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(120) NOT NULL,
  event_type VARCHAR(120) NOT NULL,
  event_version INT NOT NULL DEFAULT 1,
  aggregate_type VARCHAR(80) NULL,
  aggregate_id VARCHAR(160) NULL,
  dedupe_key VARCHAR(220) NULL,
  consumer_name VARCHAR(120) NOT NULL,
  status VARCHAR(30) NOT NULL,
  trace_id VARCHAR(120) NULL,
  payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  raw_message TEXT NOT NULL,
  error_message VARCHAR(1000) NULL,
  failure_count INT NOT NULL DEFAULT 1,
  retry_count INT NOT NULL DEFAULT 0,
  last_failed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  last_retried_at TIMESTAMPTZ NULL,
  resolved_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT uk_domain_event_failed_events_event_consumer UNIQUE (event_id, consumer_name),
  CONSTRAINT ck_domain_event_failed_events_status
    CHECK (status IN ('FAILED', 'REPROCESSING', 'RESOLVED')),
  CONSTRAINT ck_domain_event_failed_events_counts
    CHECK (failure_count >= 1 AND retry_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_domain_event_failed_events_status_updated
  ON domain_event_failed_events(status, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_domain_event_failed_events_consumer_status
  ON domain_event_failed_events(consumer_name, status, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_domain_event_failed_events_aggregate
  ON domain_event_failed_events(aggregate_type, aggregate_id);
