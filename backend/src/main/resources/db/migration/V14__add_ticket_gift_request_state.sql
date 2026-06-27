ALTER TABLE tickets
  ADD COLUMN IF NOT EXISTS owner_user_id BIGINT NULL,
  ADD COLUMN IF NOT EXISTS gift_status VARCHAR(30) NULL,
  ADD COLUMN IF NOT EXISTS gift_requested_at TIMESTAMPTZ NULL,
  ADD COLUMN IF NOT EXISTS gift_responded_at TIMESTAMPTZ NULL,
  ADD COLUMN IF NOT EXISTS gift_expires_at TIMESTAMPTZ NULL;

UPDATE tickets
SET owner_user_id = gifted_to_user_id,
    gift_status = 'ACCEPTED',
    gift_requested_at = COALESCE(gifted_at, updated_at, created_at),
    gift_responded_at = gifted_at
WHERE gifted_to_user_id IS NOT NULL
  AND gifted_at IS NOT NULL
  AND gift_status IS NULL;

UPDATE tickets
SET gift_status = 'NONE'
WHERE gift_status IS NULL;

CREATE INDEX IF NOT EXISTS idx_tickets_owner_user_id ON tickets(owner_user_id);
CREATE INDEX IF NOT EXISTS idx_tickets_gift_status_expires_at ON tickets(gift_status, gift_expires_at);
