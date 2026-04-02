ALTER TABLE games
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;

UPDATE games
SET updated_at = COALESCE(updated_at, created_at, NOW());

ALTER TABLE games
    ALTER COLUMN updated_at SET DEFAULT NOW(),
    ALTER COLUMN updated_at SET NOT NULL;
