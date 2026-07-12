# Payment 독립 서비스 분리 v1

Payment는 결제 상태 전이, PG 콜백/웹훅 정규화, 환불 상태 전이, 결제 도메인 이벤트 발행 책임을 가진다.
이번 단계에서는 `payment-service`를 별도 Spring Boot 애플리케이션으로 분리하되, DB는 기존 PostgreSQL schema를 공유한다.

## 목표

- 결제 상태 전이 API를 독립 서비스에서 실행 가능하게 한다.
- backend JPA Entity 직접 의존 없이 JDBC adapter로 payment row를 조회/변경한다.
- webhook event ledger를 DB에 남겨 중복 webhook 처리를 멱등하게 만든다.
- 결제 상태 변경 결과를 기존 `payment_domain_event_outbox` 계약으로 발행한다.
- Docker Compose에서 `payment-service`를 healthcheck 가능한 서비스로 실행한다.

## 서비스 계약

| 항목 | 값 |
| --- | --- |
| 서비스명 | `payment-service` |
| 기본 포트 | `18083` |
| Health | `GET /api/v1/health` (DB ping 포함) |
| Internal API base | `/internal/payments` |
| 내부 토큰 헤더 | `PAYMENT_INTERNAL_API_TOKEN_HEADER`, 기본 `X-Internal-Service-Token` |
| 내부 토큰 값 | `PAYMENT_INTERNAL_API_TOKEN` |

`PAYMENT_INTERNAL_API_TOKEN`이 비어 있으면 `/internal/**` 요청은 `503`으로 차단된다. 회전 중에는 `PAYMENT_INTERNAL_API_PREVIOUS_TOKEN`에 직전 토큰을 잠시 지정할 수 있다.
로컬 외 환경에서는 반드시 토큰을 설정해야 한다.

## 제공 API

- `GET /internal/payments/{paymentRequestId}`
  - 결제 snapshot 조회
- `POST /internal/payments/{paymentRequestId}/succeed`
  - READY 결제를 SUCCESS로 전이
  - `payment.succeeded.v1` outbox event 발행
- `POST /internal/payments/{paymentRequestId}/fail`
  - READY 결제를 FAILED로 전이
  - `payment.failed.v1` outbox event 발행
- `POST /internal/payments/{paymentRequestId}/cancel`
  - READY 결제는 CANCELLED로 전이하고 `payment.failed.v1` 발행
  - SUCCESS 결제는 CANCELLED로 전이하고 `payment.refund.completed.v1` 발행
- `POST /internal/payments/{paymentRequestId}/refund`
  - `cancel`과 같은 상태 전이 계약을 사용
- `POST /internal/payments/webhooks`
  - `eventId`, `paymentRequestId`, `eventType`, provider metadata를 받아 상태 전이
  - `payment_service_webhook_events.event_id` 기준으로 중복 수신 방지

## 이벤트 계약

현재 backend의 기존 outbox consumer와 호환되도록 아래 event type만 발행한다.

- `payment.succeeded.v1`
- `payment.failed.v1`
- `payment.refund.completed.v1`

공통 payload 필드는 다음 기준을 따른다.

- `eventId`
- `eventType`
- `eventVersion`
- `occurredAt`
- `paymentId`
- `paymentRequestId`
- `reservationId`
- `gameId`
- `seatId`
- `userId`
- `amount`
- `paymentStatus`
- `bookingChannel`
- `reason`
- `actorType`
- `actorId`
- `dedupeKey`
- `traceId`

`dedupeKey`는 `{eventType}:{paymentRequestId}` 형식을 사용한다.

## 현재 한계

- Payment 전용 DB/schema 분리는 아직 하지 않는다.
- Reservation/Ticket/Seat 상태 전이는 기존 backend flow와 event consumer에 남겨둔다.
- backend의 기존 결제 API는 호환성을 위해 유지한다.
- PG provider별 실제 signature 검증 라우팅은 기존 backend webhook 흐름과 병행 단계다.
- API Gateway/BFF 라우팅 전환은 후속 이슈에서 다룬다.

## 로컬 실행

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build payment-service
```

전체 스택 실행 시에는 다음 명령을 사용한다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

Health 확인:

```powershell
curl http://localhost:18083/api/v1/health
```

## 테스트

```powershell
.\backend\gradlew.bat -p payment-service spotlessCheck test --no-daemon
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1
```
