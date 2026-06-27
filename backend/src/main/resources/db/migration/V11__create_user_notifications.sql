CREATE TABLE user_notifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(40) NOT NULL,
    title VARCHAR(160) NOT NULL,
    body TEXT NOT NULL,
    target_type VARCHAR(80),
    target_id VARCHAR(160),
    dedupe_key VARCHAR(220) NOT NULL UNIQUE,
    read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_user_notifications_user_created
    ON user_notifications (user_id, created_at DESC, id DESC);
