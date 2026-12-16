-- Unscoped demo products are invalid; do not silently enroll users in a club.
DELETE FROM membership_subscriptions
WHERE plan_id IN (SELECT id FROM membership_plans WHERE team_code IS NULL);
DELETE FROM membership_benefits
WHERE plan_id IN (SELECT id FROM membership_plans WHERE team_code IS NULL);
DELETE FROM membership_plans WHERE team_code IS NULL;

ALTER TABLE membership_plans ALTER COLUMN team_code SET NOT NULL;
