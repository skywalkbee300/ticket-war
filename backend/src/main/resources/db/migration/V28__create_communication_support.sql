ALTER TABLE user_notifications
  ADD COLUMN sms_status VARCHAR(30) NOT NULL DEFAULT 'SKIPPED',
  ADD COLUMN sms_sent_at TIMESTAMPTZ NULL,
  ADD COLUMN sms_failure_message VARCHAR(500) NULL,
  ADD COLUMN sms_retry_count INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN sms_next_attempt_at TIMESTAMPTZ NULL,
  ADD COLUMN sms_last_attempt_at TIMESTAMPTZ NULL;

CREATE INDEX IF NOT EXISTS idx_user_notifications_sms_retry_due
  ON user_notifications(sms_status, sms_next_attempt_at, created_at, id);

CREATE INDEX IF NOT EXISTS idx_user_notifications_sms_status_created
  ON user_notifications(sms_status, created_at DESC);

CREATE TABLE notification_preferences (
  user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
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

CREATE TABLE support_inquiries (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users(id),
  type VARCHAR(30) NOT NULL,
  status VARCHAR(30) NOT NULL,
  subject VARCHAR(160) NOT NULL,
  body TEXT NOT NULL,
  booking_reference VARCHAR(120) NULL,
  ticket_number VARCHAR(80) NULL,
  admin_response TEXT NULL,
  answered_by BIGINT NULL,
  answered_at TIMESTAMPTZ NULL,
  closed_at TIMESTAMPTZ NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_support_inquiries_user_created
  ON support_inquiries(user_id, created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_support_inquiries_status_created
  ON support_inquiries(status, created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_support_inquiries_type_created
  ON support_inquiries(type, created_at DESC, id DESC);