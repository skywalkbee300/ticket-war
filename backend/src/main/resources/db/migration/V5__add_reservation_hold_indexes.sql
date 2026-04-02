CREATE INDEX IF NOT EXISTS idx_reservations_user_hold_active
    ON reservations (user_id, status, hold_expires_at);
