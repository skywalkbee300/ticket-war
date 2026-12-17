CREATE TABLE toss_checkout_orders (
    order_id VARCHAR(64) PRIMARY KEY,
    checkout_jti VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    game_id BIGINT NOT NULL,
    total_amount INTEGER NOT NULL CHECK (total_amount > 0),
    payment_request_ids TEXT NOT NULL,
    payment_key VARCHAR(300),
    status VARCHAR(20) NOT NULL DEFAULT 'READY',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE TABLE toss_checkout_order_items (
    payment_request_id VARCHAR(120) PRIMARY KEY,
    reservation_id BIGINT NOT NULL UNIQUE,
    order_id VARCHAR(64) NOT NULL REFERENCES toss_checkout_orders(order_id)
);
ALTER TABLE payments ALTER COLUMN provider_transaction_id TYPE VARCHAR(300);
