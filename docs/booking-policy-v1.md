# 예매 오픈 정책 v1

## 정책 요약

- 오픈 시각: 경기 시작 `open-minutes-before-game` 분 전부터 예매 가능
- 마감 시각: 경기 시작 `close-minutes-before-game` 분 전 이후 예매 불가
- 1인 최대 매수: 경기당 `max-tickets-per-user-per-game` 석
- 취소 가능 시각: 경기 시작 `cancellation-deadline-minutes-before-game` 분 전까지만 가능
- 환불 정책(v1): 결제 정산 연동 전 단계로, 결제 취소/환불 자동화는 후속 이슈에서 처리

## 서버 적용 범위

- `POST /api/v1/reservations/hold`
  - 오픈/마감 시간 정책 적용
  - 경기별 최대 매수 정책 적용
- `POST /api/v1/payments/entry`
  - 내부적으로 `holdForPayment` 경로를 통해 동일 오픈/마감/매수 정책 적용
- `DELETE /api/v1/reservations/{reservationId}/hold`
  - 취소 가능 시각 정책 적용

## 설정 키

- `RESERVATION_MAX_TICKETS_PER_USER_PER_GAME` (기본: `2`)
- `RESERVATION_OPEN_MINUTES_BEFORE_GAME` (기본: `10080`, 7일)
- `RESERVATION_CLOSE_MINUTES_BEFORE_GAME` (기본: `10`)
- `RESERVATION_CANCELLATION_DEADLINE_MINUTES_BEFORE_GAME` (기본: `30`)

## 경기장별 운영 override

- 기본 정책은 yml(`app.reservation.*`)에서 로드됩니다.
- 관리자 API에서 경기장별 override를 등록하면 해당 경기장에는 override가 우선 적용됩니다.
- 정책 우선순위:
  - `경기장 override` -> `yml 기본값`
- 관리자 API:
  - `GET /api/v1/admin/reservation-policies/stadium?stadiumName={name}`
  - `PUT /api/v1/admin/reservation-policies/stadium`

## 정책 위반 에러 코드

- `RESERVATION_BOOKING_NOT_OPEN`
- `RESERVATION_BOOKING_CLOSED`
- `RESERVATION_PURCHASE_LIMIT_EXCEEDED`
- `RESERVATION_CANCELLATION_DEADLINE_PASSED`
