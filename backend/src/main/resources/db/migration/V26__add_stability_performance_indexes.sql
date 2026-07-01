CREATE INDEX IF NOT EXISTS idx_reservations_user_id_desc
  ON reservations(user_id, id DESC);

CREATE INDEX IF NOT EXISTS idx_reservations_user_game_status_hold
  ON reservations(user_id, game_id, status, hold_expires_at);

CREATE INDEX IF NOT EXISTS idx_reservations_game_status_user
  ON reservations(game_id, status, user_id);

CREATE INDEX IF NOT EXISTS idx_reservations_booking_channel_game_status
  ON reservations(booking_channel, game_id, status, id DESC);

CREATE INDEX IF NOT EXISTS idx_payments_reservation_id
  ON payments(reservation_id);

CREATE INDEX IF NOT EXISTS idx_payments_status_responded_id
  ON payments(status, responded_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_group_booking_assigned_expiry
  ON group_booking_requests(status, expires_at, id);

CREATE INDEX IF NOT EXISTS idx_group_booking_status_id_desc
  ON group_booking_requests(status, id DESC);

CREATE INDEX IF NOT EXISTS idx_user_notifications_unread_user_created
  ON user_notifications(user_id, created_at DESC, id DESC)
  WHERE read = false;

CREATE INDEX IF NOT EXISTS idx_admin_audit_logs_action_created_id
  ON admin_audit_logs(action, created_at DESC, id DESC);
