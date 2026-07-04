WITH target_game AS (
  SELECT id
  FROM games
  WHERE home_team = '두산 베어스' AND away_team = 'LG 트윈스'
  ORDER BY id
  LIMIT 1
),
seat_layout(section, row_prefix, grade, price, row_count, seats_per_row) AS (
  VALUES
    ('비싸카드존', 'BC', 'VIP', 180000, 4, 22),
    ('네이비클럽존', 'NC', 'VIP', 160000, 5, 24),
    ('KT존', 'KT', 'R', 130000, 12, 26),
    ('1루 응원지정석', 'H1', 'R', 120000, 18, 28),
    ('3루 응원지정석', 'H3', 'R', 120000, 18, 28),
    ('1루 스카이존', 'S1', 'S', 90000, 18, 30),
    ('3루 스카이존', 'S3', 'S', 90000, 18, 30),
    ('하이파이브존', 'HF', 'A', 70000, 5, 24),
    ('3루 외야석', 'O3', 'A', 60000, 16, 32),
    ('1루 휠체어석', 'W1', 'B', 30000, 2, 10)
)
INSERT INTO seats (game_id, section, row_label, seat_number, grade, price, status)
SELECT
  target_game.id,
  seat_layout.section,
  seat_layout.row_prefix || lpad(row_no::text, 2, '0'),
  seat_no,
  seat_layout.grade,
  seat_layout.price,
  'AVAILABLE'
FROM target_game
CROSS JOIN seat_layout
CROSS JOIN LATERAL generate_series(1, seat_layout.row_count) AS rows(row_no)
CROSS JOIN LATERAL generate_series(1, seat_layout.seats_per_row) AS seats(seat_no)
ON CONFLICT (game_id, section, row_label, seat_number) DO NOTHING;

WITH target_game AS (
  SELECT id
  FROM games
  WHERE home_team = 'SSG 랜더스' AND away_team = '롯데 자이언츠'
  ORDER BY id
  LIMIT 1
),
seat_layout(section, row_prefix, grade, price, row_count, seats_per_row) AS (
  VALUES
    ('내야 테이블석', 'T', 'VIP', 170000, 4, 20),
    ('1루 응원석', 'H1', 'R', 110000, 12, 24),
    ('3루 응원석', 'H3', 'R', 110000, 12, 24),
    ('중앙 지정석', 'C', 'S', 85000, 10, 26),
    ('외야 자유석', 'O', 'A', 55000, 20, 30),
    ('가족석', 'F', 'B', 45000, 4, 20)
)
INSERT INTO seats (game_id, section, row_label, seat_number, grade, price, status)
SELECT
  target_game.id,
  seat_layout.section,
  seat_layout.row_prefix || lpad(row_no::text, 2, '0'),
  seat_no,
  seat_layout.grade,
  seat_layout.price,
  'AVAILABLE'
FROM target_game
CROSS JOIN seat_layout
CROSS JOIN LATERAL generate_series(1, seat_layout.row_count) AS rows(row_no)
CROSS JOIN LATERAL generate_series(1, seat_layout.seats_per_row) AS seats(seat_no)
ON CONFLICT (game_id, section, row_label, seat_number) DO NOTHING;
