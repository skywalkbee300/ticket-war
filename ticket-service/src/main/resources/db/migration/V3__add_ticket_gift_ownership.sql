CREATE TABLE IF NOT EXISTS ticket_gifts (
  ticket_number VARCHAR(80) PRIMARY KEY REFERENCES tickets(ticket_number) ON DELETE CASCADE,
  from_user_id BIGINT NOT NULL,
  to_user_id BIGINT NOT NULL,
  status VARCHAR(30) NOT NULL,
  requested_at TIMESTAMPTZ NOT NULL,
  responded_at TIMESTAMPTZ NULL,
  expires_at TIMESTAMPTZ NULL,
  gifted_at TIMESTAMPTZ NULL,
  message VARCHAR(255) NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ticket_gifts_recipient_status
  ON ticket_gifts(to_user_id, status, requested_at DESC);

CREATE INDEX IF NOT EXISTS idx_ticket_gifts_pending_expiry
  ON ticket_gifts(status, expires_at)
  WHERE status = 'PENDING';
