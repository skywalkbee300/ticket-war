ALTER TABLE notification_request_outbox
  ADD COLUMN trace_id VARCHAR(80) NULL;

CREATE INDEX IF NOT EXISTS idx_notification_request_outbox_trace
  ON notification_request_outbox(trace_id);
