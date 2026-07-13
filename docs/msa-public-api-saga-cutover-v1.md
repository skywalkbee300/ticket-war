# MSA Public API and Saga Cutover v1

## 목적

독립 서비스가 실제로 소유할 수 있는 Public API부터 Gateway에서 직접 라우팅하고,
결제 성공 이후 예약 확정과 티켓 발급 과정을 payment-service의 운영 가능한 Saga로 추적한다.

## 직접 라우팅

- `GET /api/v1/payments/{paymentRequestId}/receipt` -> payment-service
- `GET /api/v1/admin/msa/sagas` -> payment-service
- `POST /api/v1/admin/msa/sagas/{paymentRequestId}/retry` -> payment-service
- `POST /api/v1/admin/msa/sagas/{paymentRequestId}/compensate` -> payment-service
- Gateway는 backend의 `/internal/gateway/auth`로 JWT와 역할을 검증한다.
- 클라이언트가 보낸 사용자 ID와 역할 헤더는 사용하지 않고 Gateway가 검증한 값으로 교체한다.

## BFF fallback

다음 API는 독립 서비스가 Public 계약과 필요한 데이터를 모두 소유하기 전까지 backend BFF에
남긴다.

- Payment entry, checkout prepare/complete, webhook, refundable payment 조회
- Reservation Hold, Batch Hold, Hold release
- Ticket 목록, 상세, 선물 수락/거절/회수

reservation-service에는 Redis Hold와 좌석 선택방 정책이 없고, payment-service에는 전체 PG
checkout 계약이 없으며, ticket-service에는 사용자 목록과 선물 projection이 없다. 따라서 이
경로를 Nginx 설정만으로 직접 전환하면 기능이 깨진다.

## Saga 상태

1. 결제 성공 시 `WAITING_RESERVATION` Saga를 결제 이벤트와 같은 트랜잭션에서 생성한다.
2. `reservation.confirmed.v1` 수신 시 `WAITING_TICKET`으로 전환한다.
3. `ticket.issued.v1` 수신 시 `COMPLETED`로 전환한다.
4. 예약 실패, 취소, 만료 이벤트 수신 시 결제를 취소하고 `COMPENSATED`로 전환한다.
5. 이벤트 처리나 결제 보상이 실패하면 `MANUAL_REQUIRED`로 남긴다.
6. 이벤트 ID는 `payment_saga_events`에서 유일하게 관리해 중복 소비를 차단한다.
7. 설정된 재시도 후에도 실패한 이벤트는 원본 topic의 `.dead-letter.v1` topic으로 이동한다.

## 운영 복구

- 운영자는 Admin Ops의 결제 Saga 패널에서 `MANUAL_REQUIRED` 건을 확인한다.
- 원인이 일시적이고 데이터가 정상이라면 마지막 이벤트 재처리를 실행한다.
- 재처리로 복구할 수 없고 결제 취소가 필요한 경우 사유를 입력해 강제 보상한다.
- `AUDITOR`는 조회만 가능하며 `OPS_ADMIN`, `PAYMENT_ADMIN`, `SUPER_ADMIN`만 조치할 수 있다.
- 수동 조치 전에 결제, 예약, 티켓 상태와 `traceId`를 함께 확인한다.

## 활성화와 롤백

- `PAYMENT_SAGA_CONSUMER_ENABLED=true`로 Saga consumer를 활성화한다.
- `MSA_KAFKA_DLT_ENABLED=true`로 제한 재시도와 DLT 전송을 활성화한다.
- 기본 topic은 `reservation.events.v1,ticket.events.v1`이다.
- `docker-compose.gateway-cutover.yml`을 적용하면 위 안전 경로만 직접 라우팅한다.
- 장애 시 Saga consumer를 비활성화하고 Gateway cutover overlay를 제거하면 backend BFF 경로로
  돌아간다.
- 이미 생성된 Saga 및 이벤트 원장은 장애 분석이 끝날 때까지 삭제하지 않는다.
