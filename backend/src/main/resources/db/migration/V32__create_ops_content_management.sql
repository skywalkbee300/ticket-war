ALTER TABLE booking_ops_csv_jobs
    ADD COLUMN IF NOT EXISTS applied_rows INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS apply_report TEXT,
    ADD COLUMN IF NOT EXISTS applied_by BIGINT,
    ADD COLUMN IF NOT EXISTS applied_at TIMESTAMPTZ;

CREATE TABLE IF NOT EXISTS booking_ops_contents (
  id BIGSERIAL PRIMARY KEY,
  content_type VARCHAR(40) NOT NULL,
  content_key VARCHAR(120) NOT NULL,
  title VARCHAR(160) NOT NULL,
  body TEXT NOT NULL,
  image_url VARCHAR(500),
  target_screen VARCHAR(30) NOT NULL,
  priority INT NOT NULL DEFAULT 0,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_by BIGINT,
  updated_by BIGINT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_booking_ops_contents_screen_active
  ON booking_ops_contents (target_screen, active, priority DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_booking_ops_contents_type_key
  ON booking_ops_contents (content_type, content_key);
