ALTER TABLE tickets
  ADD COLUMN IF NOT EXISTS gifted_from_user_id BIGINT NULL,
  ADD COLUMN IF NOT EXISTS gifted_to_user_id BIGINT NULL,
  ADD COLUMN IF NOT EXISTS gifted_at TIMESTAMPTZ NULL,
  ADD COLUMN IF NOT EXISTS gift_message VARCHAR(255) NULL;

CREATE INDEX IF NOT EXISTS idx_tickets_gifted_to_user_id ON tickets(gifted_to_user_id);
CREATE INDEX IF NOT EXISTS idx_tickets_gifted_at ON tickets(gifted_at);
