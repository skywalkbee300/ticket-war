-- MSA 전환 전 릴리즈 안정화용 좌석/예매 쿼리 점검 SQL
--
-- 사용 예:
--   psql "$DATABASE_URL" -f scripts/release-candidate/seat-query-performance-review.sql
--
-- 목적:
--   9개 가상 구장 대량 좌석 seed 기준으로 좌석 조회, 예약 조회, 결제 조회가
--   어떤 인덱스를 타는지 EXPLAIN으로 확인한다.
--
-- 주의:
--   이 파일은 읽기 전용 점검 SQL이다. 실제 인덱스 추가는 별도 migration으로 분리한다.

\echo '1. 가상 구장별 좌석 수'
SELECT
  g.id AS game_id,
  g.stadium_name,
  g.home_team,
  g.away_team,
  COUNT(s.id) AS seat_count
FROM games g
JOIN seats s ON s.game_id = g.id
WHERE g.stadium_name IN (
  '잠실 야구장',
  '인천 SSG 랜더스필드',
  '수원 KT위즈파크',
  '고척 스카이돔',
  '대구 삼성라이온즈파크',
  '부산 사직야구장',
  '광주 기아챔피언스필드',
  '대전 한화생명볼파크',
  '창원 NC파크'
)
GROUP BY g.id, g.stadium_name, g.home_team, g.away_team
ORDER BY g.starts_at, g.id;

\echo '2. 좌석 구역/상태 조회 플랜'
EXPLAIN (ANALYZE, BUFFERS)
SELECT
  s.section,
  s.status,
  COUNT(*) AS count
FROM seats s
WHERE s.game_id = (
  SELECT g.id
  FROM games g
  WHERE g.stadium_name = '수원 KT위즈파크'
  ORDER BY g.starts_at DESC
  LIMIT 1
)
GROUP BY s.section, s.status
ORDER BY s.section, s.status;

\echo '3. 특정 구역 좌석 목록 조회 플랜'
EXPLAIN (ANALYZE, BUFFERS)
SELECT
  s.id,
  s.section,
  s.row_label,
  s.seat_number,
  s.grade,
  s.price,
  s.status
FROM seats s
WHERE s.game_id = (
  SELECT g.id
  FROM games g
  WHERE g.stadium_name = '수원 KT위즈파크'
  ORDER BY g.starts_at DESC
  LIMIT 1
)
  AND s.section = '1루 스카이존 401구역'
ORDER BY s.row_label, s.seat_number;

\echo '4. 활성 예약 조회 플랜'
EXPLAIN (ANALYZE, BUFFERS)
SELECT
  r.id,
  r.game_id,
  r.user_id,
  r.seat_id,
  r.status,
  r.hold_expires_at
FROM reservations r
WHERE r.game_id = (
  SELECT g.id
  FROM games g
  WHERE g.stadium_name = '수원 KT위즈파크'
  ORDER BY g.starts_at DESC
  LIMIT 1
)
  AND r.status IN ('HELD', 'CONFIRMED', 'PAYMENT_PENDING')
ORDER BY r.id DESC
LIMIT 100;

\echo '5. 결제/환불 조회 플랜'
EXPLAIN (ANALYZE, BUFFERS)
SELECT
  p.id,
  p.reservation_id,
  p.status,
  p.payment_request_id,
  p.provider_transaction_id,
  p.responded_at
FROM payments p
WHERE p.status IN ('PAID', 'REFUNDED', 'FAILED', 'CANCELLED')
ORDER BY p.responded_at DESC NULLS LAST, p.id DESC
LIMIT 100;
