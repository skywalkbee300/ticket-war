CREATE TABLE IF NOT EXISTS group_booking_requests (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users(id),
  game_id BIGINT NOT NULL REFERENCES games(id),
  requested_seat_count INTEGER NOT NULL,
  preferred_section VARCHAR(30),
  preferred_grade VARCHAR(30),
  budget_per_seat INTEGER,
  contact_name VARCHAR(80) NOT NULL,
  contact_phone VARCHAR(40) NOT NULL,
  memo VARCHAR(1000),
  status VARCHAR(30) NOT NULL,
  assigned_reservation_ids TEXT,
  assigned_at TIMESTAMPTZ,
  assigned_by_admin_id BIGINT,
  expires_at TIMESTAMPTZ,
  rejected_at TIMESTAMPTZ,
  rejection_reason VARCHAR(500),
  canceled_at TIMESTAMPTZ,
  cancel_reason VARCHAR(500),
  created_at TIMESTAMP,
  updated_at TIMESTAMP,
  CONSTRAINT ck_group_booking_requested_seat_count CHECK (requested_seat_count BETWEEN 2 AND 500),
  CONSTRAINT ck_group_booking_budget_non_negative
    CHECK (budget_per_seat IS NULL OR budget_per_seat >= 0)
);

CREATE INDEX IF NOT EXISTS idx_group_booking_user_created
  ON group_booking_requests(user_id, id DESC);

CREATE INDEX IF NOT EXISTS idx_group_booking_admin_search
  ON group_booking_requests(game_id, status, user_id, id DESC);
