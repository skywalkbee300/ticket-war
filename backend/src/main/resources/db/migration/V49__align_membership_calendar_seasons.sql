-- Retire legacy plans without deleting subscription history.
UPDATE membership_plans SET active = FALSE WHERE code NOT IN ('PRESALE_BASIC', 'SEASON_TICKET_MEMBERSHIP');
UPDATE membership_benefits SET active = FALSE
WHERE plan_id IN (SELECT id FROM membership_plans WHERE active = FALSE)
   OR audience_type NOT IN ('PRESALE', 'SEASON_TICKET_HOLDER');

UPDATE membership_plans SET description = CASE code
    WHEN 'PRESALE_BASIC' THEN '해당 연도 시즌의 선예매 자격을 제공합니다.'
    ELSE '해당 연도 시즌의 시즌권자 예매 자격을 제공합니다.' END
WHERE code IN ('PRESALE_BASIC', 'SEASON_TICKET_MEMBERSHIP');

-- Membership years use Korea time and an exclusive next-January boundary.
UPDATE membership_subscriptions s
SET starts_at = date_trunc('year', s.starts_at AT TIME ZONE 'Asia/Seoul') AT TIME ZONE 'Asia/Seoul',
    ends_at = (date_trunc('year', s.starts_at AT TIME ZONE 'Asia/Seoul') + INTERVAL '1 year') AT TIME ZONE 'Asia/Seoul'
WHERE s.plan_id IN (SELECT id FROM membership_plans WHERE code IN ('PRESALE_BASIC', 'SEASON_TICKET_MEMBERSHIP'));
