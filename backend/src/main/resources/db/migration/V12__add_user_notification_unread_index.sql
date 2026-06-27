CREATE INDEX idx_user_notifications_user_read_created
    ON user_notifications (user_id, read, created_at DESC, id DESC);
