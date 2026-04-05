# Domain Contract v1

## 1. 상태 정의

### 1.1 Seat Status
- `AVAILABLE`: 예매 가능
- `HELD`: 임시 선점
- `BOOKED`: 예약 확정
- `BLOCKED`: 관리자 차단석

### 1.2 Reservation Status
- `HOLDING`: 좌석 선점 중
- `PAYMENT_PENDING`: 결제 진행 중
- `CONFIRMED`: 예약 확정
- `EXPIRED`: 선점 만료
- `CANCELLED`: 예약 취소
- `FAILED`: 예약 실패

### 1.3 Payment Status
- `READY`: 결제 요청 생성
- `SUCCESS`: 결제 성공
- `FAILED`: 결제 실패
- `TIMEOUT`: 결제 응답 시간 초과
- `CANCELLED`: 결제 취소

## 2. 상태 전이 규칙

### 2.1 Seat 전이
- 허용: `AVAILABLE -> HELD`
- 허용: `HELD -> BOOKED`
- 허용: `HELD -> AVAILABLE`
- 허용: `BOOKED -> AVAILABLE` (취소 시)
- 금지: `BOOKED -> HELD`
- 금지: `AVAILABLE -> BOOKED`

### 2.2 Reservation 전이
- 허용: `HOLDING -> PAYMENT_PENDING`
- 허용: `HOLDING -> EXPIRED`
- 허용: `PAYMENT_PENDING -> CONFIRMED`
- 허용: `PAYMENT_PENDING -> FAILED`
- 허용: `CONFIRMED -> CANCELLED`
- 금지: `EXPIRED -> CONFIRMED`
- 금지: `FAILED -> CONFIRMED`

### 2.3 Payment 전이
- 허용: `READY -> SUCCESS`
- 허용: `READY -> FAILED`
- 허용: `READY -> TIMEOUT`
- 허용: `READY -> CANCELLED`
- 금지: `SUCCESS -> FAILED`
- 금지: `SUCCESS -> TIMEOUT`

## 3. 핵심 API v1 초안

### 3.1 좌석 조회
- `GET /api/v1/games/{gameId}/seats`
- 설명: 경기별 좌석 목록 및 상태 조회
- 응답 필드: `seatId`, `section`, `rowLabel`, `seatNumber`, `grade`, `price`, `status`

### 3.2 Hold 생성
- `POST /api/v1/reservations/hold`
- 요청 필드: `userId`, `gameId`, `seatId`
- 성공 결과:
  - 좌석 `AVAILABLE -> HELD`
  - 예약 `HOLDING`
  - `holdExpiresAt` 생성
- 실패 케이스:
  - 좌석이 이미 `HELD/BOOKED/BLOCKED`
  - 동일 사용자의 유효 hold 중복 요청

### 3.3 결제 요청
- `POST /api/v1/payments`
- 요청 필드: `reservationId`, `amount`, `idempotencyKey`
- 성공 조건:
  - 예약 상태가 `HOLDING` 또는 `PAYMENT_PENDING`
  - hold 만료 전
- 처리 결과:
  - 결제 시도 시작 시 예약 `PAYMENT_PENDING`
  - 중복 `idempotencyKey`는 동일 응답 반환

### 3.4 결제 콜백(Mock)
- `POST /api/v1/payments/{paymentRequestId}/callback`
- 요청 필드: `result(SUCCESS|FAILED|TIMEOUT)`, `providerTxId`
- 성공 처리:
  - `SUCCESS` + hold 유효: 예약 `CONFIRMED`, 좌석 `BOOKED`
- 실패 처리:
  - `FAILED|TIMEOUT`: 예약 `FAILED`, 좌석 `AVAILABLE`
- 방어 규칙:
  - 만료 후 도착한 `SUCCESS`는 확정 금지
  - 중복 성공 콜백은 1회만 반영

### 3.5 Hold 만료 배치
- 내부 스케줄러 작업: `*/5s` 또는 `*/10s`
- 처리 대상: `status=HOLDING` and `hold_expires_at < now()`
- 처리 결과:
  - 예약 `EXPIRED`
  - 좌석 `AVAILABLE`

### 3.6 결제 취소/환불
- 사용자 API: `POST /api/v1/payments/{paymentRequestId}/cancel`
- 운영 API: `POST /api/v1/admin/payments/{paymentRequestId}/cancel`
- 처리 결과:
  - 결제 `CANCELLED`
  - 예약 `CANCELLED`
  - 좌석 `AVAILABLE`
- 정책:
  - 사용자 취소는 취소 마감 시각 이후 `PAYMENT_REFUND_DEADLINE_PASSED`
  - 운영자 취소는 수동 복구 목적 경로로 사유 필수

## 4. DB 스키마 v1 기준

기준 파일: `db/migration/V1__init.sql`

- `games`: 경기 정보
- `seats`: 좌석 마스터 + 좌석 상태
- `reservations`: 예매 상태 + hold 만료 시각
- `payments`: 결제 상태 + 멱등키

핵심 제약/인덱스:
- 좌석 유니크: `(game_id, section, row_label, seat_number)`
- 결제 유니크: `payment_request_id`, `idempotency_key`
- 조회 인덱스:
  - `idx_seats_game_status`
  - `idx_reservations_seat_status`
  - `idx_reservations_hold_exp`

## 5. 서버 검증 원칙

- 상태 전이는 항상 서버가 검증한다.
- 상태 변경은 트랜잭션으로 묶어 처리한다.
- 좌석 선점 충돌 시 정확히 1건만 성공해야 한다.
- 결제 성공은 멱등 처리한다.

## 6. 이번 주 산출물 체크리스트

- [ ] 상태 Enum 코드 생성 (Seat/Reservation/Payment)
- [ ] 상태 전이 검증 유틸 구현
- [ ] `POST /reservations/hold` 구현
- [ ] hold 동시성 테스트 1건 작성

## 7. 예매 정책 v1

- 오픈 시각: 경기 시작 `open-minutes-before-game` 분 전부터 예매 가능
- 마감 시각: 경기 시작 `close-minutes-before-game` 분 전 이후 예매 차단
- 1인 최대 매수: 경기당 `max-tickets-per-user-per-game` 석
- 취소 가능 시각: 경기 시작 `cancellation-deadline-minutes-before-game` 분 전까지
- 정책 적용 우선순위:
  - `경기장 override 정책` -> `yml 기본 정책`
