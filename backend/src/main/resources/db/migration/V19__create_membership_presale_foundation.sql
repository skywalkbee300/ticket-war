CREATE TABLE membership_plans (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(60) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    price INTEGER NOT NULL DEFAULT 0,
    duration_days INTEGER NOT NULL DEFAULT 365,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE TABLE membership_benefits (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES membership_plans(id),
    audience_type VARCHAR(30) NOT NULL,
    game_id BIGINT,
    starts_at TIMESTAMPTZ,
    ends_at TIMESTAMPTZ,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX idx_membership_benefits_plan_active
    ON membership_benefits(plan_id, active);

CREATE TABLE membership_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    plan_id BIGINT NOT NULL REFERENCES membership_plans(id),
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX idx_membership_subscriptions_user_status_period
    ON membership_subscriptions(user_id, status, starts_at, ends_at);

INSERT INTO membership_plans(code, name, description, price, duration_days, active)
VALUES
    ('PRESALE_BASIC', '선예매 멤버십', '일반 예매 오픈 전 선예매 자격을 제공합니다.', 0, 365, TRUE),
    ('EARLY_PRESALE_PREMIUM', '선선예매 멤버십', '선예매보다 앞선 우선 예매 자격을 제공합니다.', 0, 365, TRUE),
    ('SEASON_TICKET_MEMBERSHIP', '시즌권 멤버십', '시즌권자 예매 자격을 제공합니다.', 0, 365, TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO membership_benefits(plan_id, audience_type, active)
SELECT id, 'PRESALE', TRUE
FROM membership_plans
WHERE code = 'PRESALE_BASIC'
  AND NOT EXISTS (
      SELECT 1 FROM membership_benefits
      WHERE plan_id = membership_plans.id AND audience_type = 'PRESALE'
  );

INSERT INTO membership_benefits(plan_id, audience_type, active)
SELECT id, 'EARLY_PRESALE', TRUE
FROM membership_plans
WHERE code = 'EARLY_PRESALE_PREMIUM'
  AND NOT EXISTS (
      SELECT 1 FROM membership_benefits
      WHERE plan_id = membership_plans.id AND audience_type = 'EARLY_PRESALE'
  );

INSERT INTO membership_benefits(plan_id, audience_type, active)
SELECT id, 'SEASON_TICKET_HOLDER', TRUE
FROM membership_plans
WHERE code = 'SEASON_TICKET_MEMBERSHIP'
  AND NOT EXISTS (
      SELECT 1 FROM membership_benefits
      WHERE plan_id = membership_plans.id AND audience_type = 'SEASON_TICKET_HOLDER'
  );
