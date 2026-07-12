CREATE TABLE notification_preference_projection_outbox (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  payload_json TEXT NOT NULL,
  status VARCHAR(30) NOT NULL,
  attempt_count INTEGER NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMPTZ,
  last_error VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL,
  processed_at TIMESTAMPTZ
);

CREATE INDEX idx_notification_preference_projection_outbox_due
  ON notification_preference_projection_outbox(status, next_retry_at, created_at, id);

CREATE OR REPLACE FUNCTION refresh_reporting_notification_failures()
RETURNS TRIGGER AS $$
DECLARE
  old_failed INTEGER := 0;
  new_failed INTEGER := 0;
BEGIN
  IF TG_OP <> 'INSERT' AND (
    OLD.email_status IN ('FAILED', 'PERMANENTLY_FAILED')
    OR OLD.sms_status IN ('FAILED', 'PERMANENTLY_FAILED')
  ) THEN
    old_failed := 1;
  END IF;
  IF TG_OP <> 'DELETE' AND (
    NEW.email_status IN ('FAILED', 'PERMANENTLY_FAILED')
    OR NEW.sms_status IN ('FAILED', 'PERMANENTLY_FAILED')
  ) THEN
    new_failed := 1;
  END IF;

  INSERT INTO reporting_operational_failures (source, failure_count, pending_count, updated_at)
  VALUES ('notification', new_failed, 0, NOW())
  ON CONFLICT (source) DO UPDATE SET
    failure_count = GREATEST(
      0,
      reporting_operational_failures.failure_count + new_failed - old_failed
    ),
    updated_at = EXCLUDED.updated_at;
  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_refresh_reporting_notification_failures ON user_notifications;
CREATE TRIGGER trg_refresh_reporting_notification_failures
AFTER INSERT OR UPDATE OF email_status, sms_status OR DELETE ON user_notifications
FOR EACH ROW EXECUTE FUNCTION refresh_reporting_notification_failures();

CREATE OR REPLACE FUNCTION refresh_reporting_support_inquiries()
RETURNS TRIGGER AS $$
DECLARE
  old_pending INTEGER := 0;
  new_pending INTEGER := 0;
BEGIN
  IF TG_OP <> 'INSERT' AND OLD.status IN ('RECEIVED', 'IN_PROGRESS') THEN
    old_pending := 1;
  END IF;
  IF TG_OP <> 'DELETE' AND NEW.status IN ('RECEIVED', 'IN_PROGRESS') THEN
    new_pending := 1;
  END IF;

  INSERT INTO reporting_operational_failures (source, failure_count, pending_count, updated_at)
  VALUES ('support-inquiry', 0, new_pending, NOW())
  ON CONFLICT (source) DO UPDATE SET
    pending_count = GREATEST(
      0,
      reporting_operational_failures.pending_count + new_pending - old_pending
    ),
    updated_at = EXCLUDED.updated_at;
  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_refresh_reporting_support_inquiries ON support_inquiries;
CREATE TRIGGER trg_refresh_reporting_support_inquiries
AFTER INSERT OR UPDATE OF status OR DELETE ON support_inquiries
FOR EACH ROW EXECUTE FUNCTION refresh_reporting_support_inquiries();
