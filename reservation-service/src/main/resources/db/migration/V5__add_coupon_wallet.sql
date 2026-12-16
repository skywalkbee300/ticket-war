CREATE TABLE reservation_coupons (
  id BIGSERIAL PRIMARY KEY,
  code VARCHAR(60) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  usage_policy VARCHAR(30) NOT NULL DEFAULT 'PUBLIC_ONCE_PER_USER'
    CHECK (usage_policy IN ('PUBLIC_REPEATABLE','PUBLIC_ONCE_PER_USER','UNIQUE_ONCE')),
  discount_type VARCHAR(20) NOT NULL CHECK (discount_type IN ('PERCENT','FIXED_AMOUNT')),
  discount_value INTEGER NOT NULL CHECK (discount_value > 0),
  game_id BIGINT NULL,
  ticket_type VARCHAR(30) NULL,
  starts_at TIMESTAMPTZ NULL,
  ends_at TIMESTAMPTZ NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CHECK (discount_type <> 'PERCENT' OR discount_value <= 100),
  CHECK (starts_at IS NULL OR starts_at < ends_at)
);
CREATE TABLE reservation_coupon_wallet (
  coupon_id BIGINT NOT NULL REFERENCES reservation_coupons(id),
  user_id BIGINT NOT NULL,
  registered_at TIMESTAMPTZ NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  PRIMARY KEY (coupon_id,user_id)
);
CREATE INDEX idx_coupon_wallet_user ON reservation_coupon_wallet(user_id);
CREATE TABLE reservation_discount_policies (
  ticket_type VARCHAR(30) PRIMARY KEY CHECK (ticket_type IN ('ADULT','YOUTH','CHILD','SENIOR','DISABLED','MERIT')),
  percent INTEGER NOT NULL DEFAULT 0 CHECK (percent BETWEEN 0 AND 100),
  requires_proof BOOLEAN NOT NULL DEFAULT FALSE
);
INSERT INTO reservation_discount_policies(ticket_type,requires_proof) VALUES
 ('ADULT',FALSE),('YOUTH',TRUE),('CHILD',TRUE),('SENIOR',TRUE),('DISABLED',TRUE),('MERIT',TRUE);
