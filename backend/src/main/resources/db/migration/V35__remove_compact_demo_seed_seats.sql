DELETE FROM seats s
USING games g
WHERE s.game_id = g.id
  AND g.home_team = '두산 베어스'
  AND g.away_team = 'LG 트윈스'
  AND s.section IN ('1루', '3루')
  AND s.row_label IN ('A', 'B')
  AND s.seat_number BETWEEN 1 AND 10;

DELETE FROM seats s
USING games g
WHERE s.game_id = g.id
  AND g.home_team = 'SSG 랜더스'
  AND g.away_team = '롯데 자이언츠'
  AND s.section = '외야'
  AND s.row_label = 'C'
  AND s.seat_number BETWEEN 1 AND 12;
