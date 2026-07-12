# Ticket/Reservation 독립 서비스 분리 v1

Reservation/Ticket은 예매 상태, 좌석 상태, 티켓 발급/검표 상태를 소유하는 핵심 도메인이다.
이번 단계에서는 `reservation-service`, `ticket-service`를 별도 Spring Boot 애플리케이션으로 분리하되, DB는 기존 PostgreSQL schema를 공유한다.

## 목표

- Reservation/Ticket 상태 전이 API를 독립 서비스에서 실행 가능하게 한다.
- backend JPA Entity 직접 의존 없이 JDBC adapter로 row를 조회/변경한다.
- Payment 성공/실패/환불 이벤트를 Reservation/Ticket 상태 전이로 연결할 수 있는 internal API 계약을 만든다.
- Reservation/Ticket 상태 변경 결과를 domain event outbox에 기록한다.
- Docker Compose에서 두 서비스를 healthcheck 가능한 서비스로 실행한다.

## 서비스 계약

| 항목 | Reservation | Ticket |
| --- | --- | --- |
| 서비스명 | `reservation-service` | `ticket-service` |
| 기본 포트 | `18084` | `18085` |
| Health | `GET /api/v1/health` | `GET /api/v1/health` |
| Internal API base | `/internal/reservations` | `/internal/tickets` |
| 내부 토큰 헤더 | `RESERVATION_INTERNAL_API_TOKEN_HEADER` | `TICKET_INTERNAL_API_TOKEN_HEADER` |
| 내부 토큰 값 | `RESERVATION_INTERNAL_API_TOKEN` | `TICKET_INTERNAL_API_TOKEN` |

내부 토큰 값이 비어 있으면 `/internal/**` 요청은 `503`으로 차단된다. 회전 중에는 서비스별 `*_INTERNAL_API_PREVIOUS_TOKEN`에 직전 토큰을 잠시 지정할 수 있다.
로컬 외 환경에서는 반드시 토큰을 설정해야 한다.

## Reservation API

- `GET /internal/reservations/{reservationId}`
  - 예약 snapshot 조회
- `POST /internal/reservations/{reservationId}/confirm`
  - `PAYMENT_PENDING` 예약을 `CONFIRMED`로 전이하고 좌석을 `BOOKED`로 보정
- `POST /internal/reservations/{reservationId}/cancel`
  - 취소 가능한 예약을 `CANCELLED`로 전이하고 좌석을 `AVAILABLE`로 보정
- `POST /internal/reservations/{reservationId}/expire`
  - hold/payment pending 예약을 `EXPIRED`로 전이하고 좌석을 `AVAILABLE`로 보정
- `POST /internal/reservations/payment-events`
  - `payment.succeeded.v1`, `payment.failed.v1`, `payment.refund.completed.v1` 계열 이벤트를 예약 상태 전이로 normalize

## Ticket API

- `GET /internal/tickets/{ticketNumber}`
  - 티켓 snapshot 조회
- `POST /internal/tickets/issue`
  - 성공 결제와 확정 예약을 기준으로 티켓을 멱등 발급
- `POST /internal/tickets/{ticketNumber}/cancel`
  - 발급 티켓을 취소 상태로 전이
- `POST /internal/tickets/{ticketNumber}/check-in`
  - 발급 티켓을 검표 완료 상태로 전이

## 이벤트 계약

Reservation은 다음 event type을 `reservation_domain_event_outbox`에 기록한다.

- `reservation.confirmed.v1`
- `reservation.cancelled.v1`
- `reservation.expired.v1`
- `reservation.failed.v1`

Ticket은 다음 event type을 `ticket_domain_event_outbox`에 기록한다.

- `ticket.issued.v1`
- `ticket.cancelled.v1`
- `ticket.checked-in.v1`

`dedupeKey`는 `{eventType}:{aggregateId}` 형식을 사용한다.

## 현재 한계

- Reservation/Ticket 전용 DB/schema 분리는 아직 하지 않는다.
- Kafka/SQS 같은 외부 broker는 아직 도입하지 않는다.
- 기존 public API는 backend가 계속 제공한다.
- backend가 실제 사용자 흐름을 완전히 새 서비스로 라우팅하는 작업은 후속 Gateway/DB 격리 단계에서 진행한다.

## 로컬 실행

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build reservation-service ticket-service
```

서비스 테스트:

```powershell
.\backend\gradlew.bat -p reservation-service spotlessCheck test --no-daemon
.\backend\gradlew.bat -p ticket-service spotlessCheck test --no-daemon
```
