WITH virtual_stadiums(
  template_name,
  stadium_name,
  description,
  home_team,
  away_team,
  day_offset,
  starts_time,
  price_delta
) AS (
  VALUES
    ('잠실형 가상 좌석 템플릿', '잠실 야구장', '대형 내야/외야 균형형 가상 좌석 템플릿', '두산 베어스', 'LG 트윈스', 3, TIME '18:30', 0),
    ('문학형 가상 좌석 템플릿', '인천 SSG 랜더스필드', '외야와 응원 구역 비중이 큰 가상 좌석 템플릿', 'SSG 랜더스', '롯데 자이언츠', 4, TIME '17:00', -3000),
    ('수원형 가상 좌석 템플릿', '수원 KT위즈파크', '스카이존과 응원지정석 중심의 가상 좌석 템플릿', 'kt wiz', '키움 히어로즈', 5, TIME '18:30', -5000),
    ('고척돔형 가상 좌석 템플릿', '고척 스카이돔', '돔구장형 프리미엄/스카이 구역 가상 좌석 템플릿', '키움 히어로즈', '한화 이글스', 6, TIME '14:00', 2000),
    ('대구형 가상 좌석 템플릿', '대구 삼성라이온즈파크', '내야 테이블과 외야 자유석을 함께 둔 가상 좌석 템플릿', '삼성 라이온즈', 'NC 다이노스', 7, TIME '18:30', -2000),
    ('사직형 가상 좌석 템플릿', '부산 사직야구장', '응원석과 외야석 비중이 큰 가상 좌석 템플릿', '롯데 자이언츠', 'KIA 타이거즈', 8, TIME '17:00', -4000),
    ('광주형 가상 좌석 템플릿', '광주 기아챔피언스필드', '가족석/테이블석을 포함한 가상 좌석 템플릿', 'KIA 타이거즈', '두산 베어스', 9, TIME '18:30', -1000),
    ('대전형 가상 좌석 템플릿', '대전 한화생명볼파크', '신축 구장형 구역 구성을 가정한 가상 좌석 템플릿', '한화 이글스', '삼성 라이온즈', 10, TIME '18:30', 1000),
    ('창원형 가상 좌석 템플릿', '창원 NC파크', '내야 시야와 외야 구역을 균형 있게 둔 가상 좌석 템플릿', 'NC 다이노스', 'kt wiz', 11, TIME '17:00', -2000)
)
INSERT INTO stadium_seat_templates (name, stadium_name, description, active, created_at, updated_at)
SELECT template_name, stadium_name, description, TRUE, NOW(), NOW()
FROM virtual_stadiums
ON CONFLICT (name) DO UPDATE
SET
  stadium_name = EXCLUDED.stadium_name,
  description = EXCLUDED.description,
  active = TRUE,
  updated_at = NOW();

WITH virtual_stadiums(template_name, price_delta) AS (
  VALUES
    ('잠실형 가상 좌석 템플릿', 0),
    ('문학형 가상 좌석 템플릿', -3000),
    ('수원형 가상 좌석 템플릿', -5000),
    ('고척돔형 가상 좌석 템플릿', 2000),
    ('대구형 가상 좌석 템플릿', -2000),
    ('사직형 가상 좌석 템플릿', -4000),
    ('광주형 가상 좌석 템플릿', -1000),
    ('대전형 가상 좌석 템플릿', 1000),
    ('창원형 가상 좌석 템플릿', -2000)
),
seat_layout(section, row_count, seats_per_row, grade, base_price) AS (
  VALUES
    ('중앙 테이블석 101구역', 4, 20, 'VIP', 180000),
    ('1루 응원지정석 201구역', 12, 28, 'R', 120000),
    ('1루 응원지정석 202구역', 12, 28, 'R', 120000),
    ('3루 응원지정석 301구역', 12, 28, 'R', 120000),
    ('3루 응원지정석 302구역', 12, 28, 'R', 120000),
    ('1루 스카이존 401구역', 14, 30, 'S', 90000),
    ('1루 스카이존 402구역', 14, 30, 'S', 90000),
    ('3루 스카이존 501구역', 14, 30, 'S', 90000),
    ('3루 스카이존 502구역', 14, 30, 'S', 90000),
    ('외야 자유석 601구역', 12, 36, 'A', 60000),
    ('외야 자유석 602구역', 12, 36, 'A', 60000),
    ('가족석 701구역', 4, 24, 'B', 45000),
    ('휠체어석 801구역', 2, 10, 'B', 30000)
),
target_templates AS (
  SELECT t.id, vs.template_name, vs.price_delta
  FROM virtual_stadiums vs
  JOIN stadium_seat_templates t ON t.name = vs.template_name
)
DELETE FROM stadium_seat_template_rules r
USING target_templates t
WHERE r.template_id = t.id;

WITH virtual_stadiums(template_name, price_delta) AS (
  VALUES
    ('잠실형 가상 좌석 템플릿', 0),
    ('문학형 가상 좌석 템플릿', -3000),
    ('수원형 가상 좌석 템플릿', -5000),
    ('고척돔형 가상 좌석 템플릿', 2000),
    ('대구형 가상 좌석 템플릿', -2000),
    ('사직형 가상 좌석 템플릿', -4000),
    ('광주형 가상 좌석 템플릿', -1000),
    ('대전형 가상 좌석 템플릿', 1000),
    ('창원형 가상 좌석 템플릿', -2000)
),
seat_layout(section, row_count, seats_per_row, grade, base_price) AS (
  VALUES
    ('중앙 테이블석 101구역', 4, 20, 'VIP', 180000),
    ('1루 응원지정석 201구역', 12, 28, 'R', 120000),
    ('1루 응원지정석 202구역', 12, 28, 'R', 120000),
    ('3루 응원지정석 301구역', 12, 28, 'R', 120000),
    ('3루 응원지정석 302구역', 12, 28, 'R', 120000),
    ('1루 스카이존 401구역', 14, 30, 'S', 90000),
    ('1루 스카이존 402구역', 14, 30, 'S', 90000),
    ('3루 스카이존 501구역', 14, 30, 'S', 90000),
    ('3루 스카이존 502구역', 14, 30, 'S', 90000),
    ('외야 자유석 601구역', 12, 36, 'A', 60000),
    ('외야 자유석 602구역', 12, 36, 'A', 60000),
    ('가족석 701구역', 4, 24, 'B', 45000),
    ('휠체어석 801구역', 2, 10, 'B', 30000)
)
INSERT INTO stadium_seat_template_rules (
  template_id,
  section,
  row_start,
  row_end,
  seat_start,
  seat_end,
  grade,
  price,
  created_at,
  updated_at
)
SELECT
  t.id,
  l.section,
  1,
  l.row_count,
  1,
  l.seats_per_row,
  l.grade,
  GREATEST(1000, l.base_price + vs.price_delta),
  NOW(),
  NOW()
FROM virtual_stadiums vs
JOIN stadium_seat_templates t ON t.name = vs.template_name
CROSS JOIN seat_layout l;

WITH virtual_stadiums(
  home_team,
  away_team,
  stadium_name,
  day_offset,
  starts_time
) AS (
  VALUES
    ('두산 베어스', 'LG 트윈스', '잠실 야구장', 3, TIME '18:30'),
    ('SSG 랜더스', '롯데 자이언츠', '인천 SSG 랜더스필드', 4, TIME '17:00'),
    ('kt wiz', '키움 히어로즈', '수원 KT위즈파크', 5, TIME '18:30'),
    ('키움 히어로즈', '한화 이글스', '고척 스카이돔', 6, TIME '14:00'),
    ('삼성 라이온즈', 'NC 다이노스', '대구 삼성라이온즈파크', 7, TIME '18:30'),
    ('롯데 자이언츠', 'KIA 타이거즈', '부산 사직야구장', 8, TIME '17:00'),
    ('KIA 타이거즈', '두산 베어스', '광주 기아챔피언스필드', 9, TIME '18:30'),
    ('한화 이글스', '삼성 라이온즈', '대전 한화생명볼파크', 10, TIME '18:30'),
    ('NC 다이노스', 'kt wiz', '창원 NC파크', 11, TIME '17:00')
)
INSERT INTO games (home_team, away_team, starts_at, stadium_name, status, status_reason, created_at, updated_at)
SELECT
  vs.home_team,
  vs.away_team,
  ((CURRENT_DATE + vs.day_offset) + vs.starts_time) AT TIME ZONE 'Asia/Seoul',
  vs.stadium_name,
  'SCHEDULED',
  NULL,
  NOW(),
  NOW()
FROM virtual_stadiums vs
WHERE NOT EXISTS (
  SELECT 1
  FROM games g
  WHERE g.home_team = vs.home_team
    AND g.away_team = vs.away_team
    AND g.stadium_name = vs.stadium_name
);

WITH virtual_stadiums(
  home_team,
  away_team,
  stadium_name,
  day_offset,
  starts_time
) AS (
  VALUES
    ('두산 베어스', 'LG 트윈스', '잠실 야구장', 3, TIME '18:30'),
    ('SSG 랜더스', '롯데 자이언츠', '인천 SSG 랜더스필드', 4, TIME '17:00'),
    ('kt wiz', '키움 히어로즈', '수원 KT위즈파크', 5, TIME '18:30'),
    ('키움 히어로즈', '한화 이글스', '고척 스카이돔', 6, TIME '14:00'),
    ('삼성 라이온즈', 'NC 다이노스', '대구 삼성라이온즈파크', 7, TIME '18:30'),
    ('롯데 자이언츠', 'KIA 타이거즈', '부산 사직야구장', 8, TIME '17:00'),
    ('KIA 타이거즈', '두산 베어스', '광주 기아챔피언스필드', 9, TIME '18:30'),
    ('한화 이글스', '삼성 라이온즈', '대전 한화생명볼파크', 10, TIME '18:30'),
    ('NC 다이노스', 'kt wiz', '창원 NC파크', 11, TIME '17:00')
)
UPDATE games g
SET
  starts_at = ((CURRENT_DATE + vs.day_offset) + vs.starts_time) AT TIME ZONE 'Asia/Seoul',
  status = 'SCHEDULED',
  status_reason = NULL,
  updated_at = NOW()
FROM virtual_stadiums vs
WHERE g.home_team = vs.home_team
  AND g.away_team = vs.away_team
  AND g.stadium_name = vs.stadium_name;

WITH virtual_stadiums(
  home_team,
  away_team,
  stadium_name
) AS (
  VALUES
    ('두산 베어스', 'LG 트윈스', '잠실 야구장'),
    ('SSG 랜더스', '롯데 자이언츠', '인천 SSG 랜더스필드'),
    ('kt wiz', '키움 히어로즈', '수원 KT위즈파크'),
    ('키움 히어로즈', '한화 이글스', '고척 스카이돔'),
    ('삼성 라이온즈', 'NC 다이노스', '대구 삼성라이온즈파크'),
    ('롯데 자이언츠', 'KIA 타이거즈', '부산 사직야구장'),
    ('KIA 타이거즈', '두산 베어스', '광주 기아챔피언스필드'),
    ('한화 이글스', '삼성 라이온즈', '대전 한화생명볼파크'),
    ('NC 다이노스', 'kt wiz', '창원 NC파크')
)
DELETE FROM seats s
USING games g, virtual_stadiums vs
WHERE s.game_id = g.id
  AND g.home_team = vs.home_team
  AND g.away_team = vs.away_team
  AND g.stadium_name = vs.stadium_name;

WITH virtual_stadiums(
  home_team,
  away_team,
  stadium_name,
  price_delta
) AS (
  VALUES
    ('두산 베어스', 'LG 트윈스', '잠실 야구장', 0),
    ('SSG 랜더스', '롯데 자이언츠', '인천 SSG 랜더스필드', -3000),
    ('kt wiz', '키움 히어로즈', '수원 KT위즈파크', -5000),
    ('키움 히어로즈', '한화 이글스', '고척 스카이돔', 2000),
    ('삼성 라이온즈', 'NC 다이노스', '대구 삼성라이온즈파크', -2000),
    ('롯데 자이언츠', 'KIA 타이거즈', '부산 사직야구장', -4000),
    ('KIA 타이거즈', '두산 베어스', '광주 기아챔피언스필드', -1000),
    ('한화 이글스', '삼성 라이온즈', '대전 한화생명볼파크', 1000),
    ('NC 다이노스', 'kt wiz', '창원 NC파크', -2000)
),
seat_layout(section, row_count, seats_per_row, grade, base_price) AS (
  VALUES
    ('중앙 테이블석 101구역', 4, 20, 'VIP', 180000),
    ('1루 응원지정석 201구역', 12, 28, 'R', 120000),
    ('1루 응원지정석 202구역', 12, 28, 'R', 120000),
    ('3루 응원지정석 301구역', 12, 28, 'R', 120000),
    ('3루 응원지정석 302구역', 12, 28, 'R', 120000),
    ('1루 스카이존 401구역', 14, 30, 'S', 90000),
    ('1루 스카이존 402구역', 14, 30, 'S', 90000),
    ('3루 스카이존 501구역', 14, 30, 'S', 90000),
    ('3루 스카이존 502구역', 14, 30, 'S', 90000),
    ('외야 자유석 601구역', 12, 36, 'A', 60000),
    ('외야 자유석 602구역', 12, 36, 'A', 60000),
    ('가족석 701구역', 4, 24, 'B', 45000),
    ('휠체어석 801구역', 2, 10, 'B', 30000)
)
INSERT INTO seats (game_id, section, row_label, seat_number, grade, price, status, created_at, updated_at)
SELECT
  g.id,
  l.section,
  CHR(64 + row_no),
  seat_no,
  l.grade,
  GREATEST(1000, l.base_price + vs.price_delta),
  CASE
    WHEN l.section LIKE '%휠체어%' THEN 'AVAILABLE'
    WHEN row_no = 1 AND seat_no IN (1, 2) AND l.section LIKE '%테이블%' THEN 'RESERVED'
    WHEN MOD(row_no + seat_no, 47) = 0 THEN 'BLOCKED'
    ELSE 'AVAILABLE'
  END,
  NOW(),
  NOW()
FROM games g
JOIN virtual_stadiums vs
  ON g.home_team = vs.home_team
  AND g.away_team = vs.away_team
  AND g.stadium_name = vs.stadium_name
CROSS JOIN seat_layout l
CROSS JOIN LATERAL generate_series(1, l.row_count) AS rows(row_no)
CROSS JOIN LATERAL generate_series(1, l.seats_per_row) AS seat_numbers(seat_no)
ON CONFLICT (game_id, section, row_label, seat_number) DO NOTHING;
