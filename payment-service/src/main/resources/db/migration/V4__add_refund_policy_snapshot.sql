ALTER TABLE payments
  ADD COLUMN IF NOT EXISTS refundable_until TIMESTAMPTZ NULL,
  ADD COLUMN IF NOT EXISTS settlement_closed BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_payments_user_refundable
  ON payments(user_id, refundable_until DESC)
  WHERE status = 'SUCCESS' AND settlement_closed = FALSE;
