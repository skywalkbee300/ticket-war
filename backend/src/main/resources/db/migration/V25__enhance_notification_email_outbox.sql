ALTER TABLE user_notifications
  ADD COLUMN email_retry_count INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN email_next_attempt_at TIMESTAMPTZ NULL,
  ADD COLUMN email_last_attempt_at TIMESTAMPTZ NULL;

CREATE INDEX IF NOT EXISTS idx_user_notifications_email_retry_due
  ON user_notifications(email_status, email_next_attempt_at, created_at, id);
