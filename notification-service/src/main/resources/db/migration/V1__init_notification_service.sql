CREATE TABLE IF NOT EXISTS notification_user_contacts (
  id BIGINT PRIMARY KEY,
  email VARCHAR(120) NOT NULL,
  phone_number VARCHAR(30) NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS notification_preferences (
  user_id BIGINT PRIMARY KEY,
  email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  sms_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  phone_number VARCHAR(30) NULL,
  payment_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  refund_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  resale_offer_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  game_change_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  inquiry_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_notifications (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  type VARCHAR(40) NOT NULL,
  title VARCHAR(160) NOT NULL,
  body TEXT NOT NULL,
  target_type VARCHAR(80) NULL,
  target_id VARCHAR(160) NULL,
  dedupe_key VARCHAR(220) NOT NULL UNIQUE,
  read BOOLEAN NOT NULL DEFAULT FALSE,
  read_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL,
  email_status VARCHAR(30) NOT NULL DEFAULT 'SKIPPED',
  email_sent_at TIMESTAMPTZ NULL,
  email_failure_message VARCHAR(500) NULL,
  email_retry_count INTEGER NOT NULL DEFAULT 0,
  email_next_attempt_at TIMESTAMPTZ NULL,
  email_last_attempt_at TIMESTAMPTZ NULL,
  sms_status VARCHAR(30) NOT NULL DEFAULT 'SKIPPED',
  sms_sent_at TIMESTAMPTZ NULL,
  sms_failure_message VARCHAR(500) NULL,
  sms_retry_count INTEGER NOT NULL DEFAULT 0,
  sms_next_attempt_at TIMESTAMPTZ NULL,
  sms_last_attempt_at TIMESTAMPTZ NULL
);

CREATE INDEX IF NOT EXISTS idx_user_notifications_user_created
  ON user_notifications(user_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_user_notifications_email_retry_due
  ON user_notifications(email_status, email_next_attempt_at, created_at, id);
CREATE INDEX IF NOT EXISTS idx_user_notifications_sms_retry_due
  ON user_notifications(sms_status, sms_next_attempt_at, created_at, id);

CREATE TABLE IF NOT EXISTS notification_request_outbox (
  id BIGSERIAL PRIMARY KEY,
  event_id VARCHAR(80) NOT NULL UNIQUE,
  event_type VARCHAR(80) NOT NULL,
  event_version INTEGER NOT NULL,
  source_type VARCHAR(80) NOT NULL,
  source_id VARCHAR(160) NOT NULL,
  dedupe_key VARCHAR(220) NOT NULL UNIQUE,
  trace_id VARCHAR(80) NULL,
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
