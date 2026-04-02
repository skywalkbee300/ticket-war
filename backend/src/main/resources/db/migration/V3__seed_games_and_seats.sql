INSERT INTO games (home_team, away_team, starts_at, stadium_name)
VALUES
    ('두산 베어스', 'LG 트윈스', '2026-04-10T18:30:00+09:00', '잠실 야구장'),
    ('SSG 랜더스', '롯데 자이언츠', '2026-04-11T17:00:00+09:00', '인천 SSG 랜더스필드');

INSERT INTO seats (game_id, section, row_label, seat_number, grade, price, status)
SELECT g.id, '1루', 'A', s.no, 'R', 120000, 'AVAILABLE'
FROM games g
CROSS JOIN generate_series(1, 10) AS s(no)
WHERE g.home_team = '두산 베어스' AND g.away_team = 'LG 트윈스';

INSERT INTO seats (game_id, section, row_label, seat_number, grade, price, status)
SELECT g.id, '3루', 'B', s.no, 'S', 90000, 'AVAILABLE'
FROM games g
CROSS JOIN generate_series(1, 10) AS s(no)
WHERE g.home_team = '두산 베어스' AND g.away_team = 'LG 트윈스';

INSERT INTO seats (game_id, section, row_label, seat_number, grade, price, status)
SELECT g.id, '외야', 'C', s.no, 'A', 60000, 'AVAILABLE'
FROM games g
CROSS JOIN generate_series(1, 12) AS s(no)
WHERE g.home_team = 'SSG 랜더스' AND g.away_team = '롯데 자이언츠';
