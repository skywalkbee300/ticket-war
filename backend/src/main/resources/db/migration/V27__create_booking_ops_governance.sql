CREATE TABLE IF NOT EXISTS booking_ops_notices (
  id BIGSERIAL PRIMARY KEY,
  title VARCHAR(120) NOT NULL,
  message TEXT NOT NULL,
  target_screen VARCHAR(30) NOT NULL,
  priority INTEGER NOT NULL DEFAULT 0,
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at TIMESTAMPTZ NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_by BIGINT,
  updated_by BIGINT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_booking_ops_notices_active_screen_period
  ON booking_ops_notices(active, target_screen, starts_at, ends_at, priority DESC, id DESC);

CREATE TABLE IF NOT EXISTS booking_ops_approval_requests (
  id BIGSERIAL PRIMARY KEY,
  request_type VARCHAR(40) NOT NULL,
  target_id VARCHAR(120) NOT NULL,
  summary VARCHAR(200) NOT NULL,
  payload TEXT NOT NULL,
  status VARCHAR(30) NOT NULL,
  requested_by BIGINT,
  reviewed_by BIGINT,
  reason VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  reviewed_at TIMESTAMPTZ,
  applied_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_booking_ops_approvals_status_created
  ON booking_ops_approval_requests(status, created_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS booking_ops_csv_jobs (
  id BIGSERIAL PRIMARY KEY,
  job_type VARCHAR(40) NOT NULL,
  file_name VARCHAR(200) NOT NULL,
  status VARCHAR(30) NOT NULL,
  total_rows INTEGER NOT NULL,
  valid_rows INTEGER NOT NULL,
  invalid_rows INTEGER NOT NULL,
  preview_json TEXT NOT NULL,
  failure_report TEXT,
  created_by BIGINT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_booking_ops_csv_jobs_type_created
  ON booking_ops_csv_jobs(job_type, created_at DESC, id DESC);
