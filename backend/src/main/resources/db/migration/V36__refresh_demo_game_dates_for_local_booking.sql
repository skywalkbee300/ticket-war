UPDATE games
SET
  starts_at = ((CURRENT_DATE + 3) + TIME '18:30') AT TIME ZONE 'Asia/Seoul',
  status = 'SCHEDULED',
  status_reason = NULL,
  updated_at = NOW()
WHERE home_team = '두산 베어스'
  AND away_team = 'LG 트윈스'
  AND stadium_name = '잠실 야구장';

UPDATE games
SET
  starts_at = ((CURRENT_DATE + 4) + TIME '17:00') AT TIME ZONE 'Asia/Seoul',
  status = 'SCHEDULED',
  status_reason = NULL,
  updated_at = NOW()
WHERE home_team = 'SSG 랜더스'
  AND away_team = '롯데 자이언츠'
  AND stadium_name = '인천 SSG 랜더스필드';
