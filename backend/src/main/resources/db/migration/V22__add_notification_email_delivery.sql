ALTER TABLE user_notifications
  ADD COLUMN email_status VARCHAR(30) NOT NULL DEFAULT 'SKIPPED',
  ADD COLUMN email_sent_at TIMESTAMPTZ NULL,
  ADD COLUMN email_failure_message VARCHAR(500) NULL;

CREATE INDEX IF NOT EXISTS idx_user_notifications_email_status_created
  ON user_notifications(email_status, created_at DESC);
