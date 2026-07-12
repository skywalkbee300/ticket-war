\set ON_ERROR_STOP on

DO $$
DECLARE
  virtual_game_count INTEGER;
  virtual_seat_count INTEGER;
  invalid_game_count INTEGER;
  invalid_section_count INTEGER;
  duplicate_seat_count INTEGER;
  invalid_seat_count INTEGER;
  non_contiguous_row_count INTEGER;
  invalid_template_count INTEGER;
  virtual_template_count INTEGER;
BEGIN
  SELECT COUNT(*) INTO virtual_game_count
  FROM games
  WHERE stadium_name IN (
    '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
    '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
    '대전 한화생명볼파크', '창원 NC파크'
  );

  IF virtual_game_count <> 9 THEN
    RAISE EXCEPTION 'Expected 9 virtual stadium games, found %', virtual_game_count;
  END IF;

  SELECT COUNT(*) INTO virtual_seat_count
  FROM seats s
  JOIN games g ON g.id = s.game_id
  WHERE g.stadium_name IN (
    '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
    '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
    '대전 한화생명볼파크', '창원 NC파크'
  );

  IF virtual_seat_count <> 36756 THEN
    RAISE EXCEPTION 'Expected 36756 virtual stadium seats, found %', virtual_seat_count;
  END IF;

  SELECT COUNT(*) INTO invalid_game_count
  FROM (
    SELECT g.id
    FROM games g
    JOIN seats s ON s.game_id = g.id
    WHERE g.stadium_name IN (
      '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
      '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
      '대전 한화생명볼파크', '창원 NC파크'
    )
    GROUP BY g.id
    HAVING COUNT(*) <> 4084 OR COUNT(DISTINCT s.section) <> 13
  ) invalid_games;

  IF invalid_game_count > 0 THEN
    RAISE EXCEPTION '% virtual games do not contain 4084 seats across 13 sections', invalid_game_count;
  END IF;

  SELECT COUNT(*) INTO invalid_section_count
  FROM (
    SELECT g.id, s.section
    FROM games g
    JOIN seats s ON s.game_id = g.id
    WHERE g.stadium_name IN (
      '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
      '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
      '대전 한화생명볼파크', '창원 NC파크'
    )
    GROUP BY g.id, s.section
    HAVING COUNT(*) NOT IN (20, 80, 96, 336, 420, 432)
  ) invalid_sections;

  IF invalid_section_count > 0 THEN
    RAISE EXCEPTION '% virtual stadium sections have an unexpected capacity', invalid_section_count;
  END IF;

  SELECT COUNT(*) INTO duplicate_seat_count
  FROM (
    SELECT s.game_id, s.section, s.row_label, s.seat_number
    FROM seats s
    JOIN games g ON g.id = s.game_id
    WHERE g.stadium_name IN (
      '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
      '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
      '대전 한화생명볼파크', '창원 NC파크'
    )
    GROUP BY s.game_id, s.section, s.row_label, s.seat_number
    HAVING COUNT(*) > 1
  ) duplicates;

  IF duplicate_seat_count > 0 THEN
    RAISE EXCEPTION 'Found % duplicate virtual stadium seat keys', duplicate_seat_count;
  END IF;

  SELECT COUNT(*) INTO invalid_seat_count
  FROM seats s
  JOIN games g ON g.id = s.game_id
  WHERE g.stadium_name IN (
    '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
    '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
    '대전 한화생명볼파크', '창원 NC파크'
  )
    AND (s.price <= 0 OR s.seat_number <= 0 OR s.row_label = ''
      OR s.status NOT IN ('AVAILABLE', 'HELD', 'BOOKED', 'RESERVED', 'BLOCKED'));

  IF invalid_seat_count > 0 THEN
    RAISE EXCEPTION 'Found % virtual stadium seats with invalid price, number, row, or status', invalid_seat_count;
  END IF;

  SELECT COUNT(*) INTO non_contiguous_row_count
  FROM (
    SELECT s.game_id, s.section, s.row_label
    FROM seats s
    JOIN games g ON g.id = s.game_id
    WHERE g.stadium_name IN (
      '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
      '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
      '대전 한화생명볼파크', '창원 NC파크'
    )
    GROUP BY s.game_id, s.section, s.row_label
    HAVING MIN(s.seat_number) <> 1 OR MAX(s.seat_number) <> COUNT(*)
  ) non_contiguous_rows;

  IF non_contiguous_row_count > 0 THEN
    RAISE EXCEPTION 'Found % virtual stadium rows with non-contiguous seat numbering', non_contiguous_row_count;
  END IF;

  SELECT COUNT(*) INTO virtual_template_count
  FROM stadium_seat_templates
  WHERE name LIKE '%가상 좌석 템플릿';

  IF virtual_template_count <> 9 THEN
    RAISE EXCEPTION 'Expected 9 virtual stadium templates, found %', virtual_template_count;
  END IF;

  SELECT COUNT(*) INTO invalid_template_count
  FROM (
    SELECT t.id
    FROM stadium_seat_templates t
    LEFT JOIN stadium_seat_template_rules r ON r.template_id = t.id
    WHERE t.name LIKE '%가상 좌석 템플릿'
    GROUP BY t.id
    HAVING COUNT(r.id) <> 13 OR BOOL_OR(r.price <= 0)
  ) invalid_templates;

  IF invalid_template_count > 0 THEN
    RAISE EXCEPTION '% virtual stadium templates do not contain 13 valid rules', invalid_template_count;
  END IF;
END $$;

SELECT
  g.stadium_name,
  COUNT(s.id) AS seat_count,
  COUNT(DISTINCT s.section) AS section_count,
  MIN(s.price) AS minimum_price,
  MAX(s.price) AS maximum_price
FROM games g
JOIN seats s ON s.game_id = g.id
WHERE g.stadium_name IN (
  '잠실 야구장', '인천 SSG 랜더스필드', '수원 KT위즈파크', '고척 스카이돔',
  '대구 삼성라이온즈파크', '부산 사직야구장', '광주 기아챔피언스필드',
  '대전 한화생명볼파크', '창원 NC파크'
)
GROUP BY g.stadium_name
ORDER BY g.stadium_name;
