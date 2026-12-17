ALTER TABLE membership_plans ADD COLUMN team_code VARCHAR(20);
ALTER TABLE membership_plans ADD CONSTRAINT ck_membership_team_code CHECK (
    team_code IS NULL OR team_code IN ('DOOSAN','LG','SSG','KT','KIWOOM','SAMSUNG','LOTTE','KIA','HANWHA','NC')
);
ALTER TABLE membership_plans ADD CONSTRAINT ck_membership_team_plan CHECK (
    team_code IS NULL OR code IN (team_code || '_PRESALE_BASIC', team_code || '_SEASON_TICKET_MEMBERSHIP')
);

-- Preserve unassigned subscriptions for history; never guess a user's club.
UPDATE membership_plans SET active = FALSE WHERE team_code IS NULL;

INSERT INTO membership_plans(code,name,description,price,duration_days,active,team_code)
SELECT t.code || '_' || p.code, t.name || ' ' || p.name, p.description, 0, 365, TRUE, t.code
FROM (VALUES ('DOOSAN','두산 베어스'),('LG','LG 트윈스'),('SSG','SSG 랜더스'),('KT','kt wiz'),
             ('KIWOOM','키움 히어로즈'),('SAMSUNG','삼성 라이온즈'),('LOTTE','롯데 자이언츠'),
             ('KIA','KIA 타이거즈'),('HANWHA','한화 이글스'),('NC','NC 다이노스')) AS t(code,name)
CROSS JOIN (VALUES
    ('PRESALE_BASIC','선예매 멤버십','해당 구단의 당해 연도 홈경기에 선예매 자격을 제공합니다.'),
    ('SEASON_TICKET_MEMBERSHIP','시즌권','해당 구단의 당해 연도 홈경기 시즌권 자격입니다. 좌석은 관리자 배정 후 경기별 티켓으로 확인합니다.')
) AS p(code,name,description);

INSERT INTO membership_benefits(plan_id,audience_type,active)
SELECT id, CASE WHEN code LIKE '%_PRESALE_BASIC' THEN 'PRESALE' ELSE 'SEASON_TICKET_HOLDER' END, TRUE
FROM membership_plans WHERE team_code IS NOT NULL;
