# MSA Event/Saga Transition v1

이 문서는 broker 도입 전 단계에서 결제, 예약, 티켓, 알림 흐름을 이벤트 기반 Saga로 전환하기 위한 기준을 정리한다.

## 목표

- payment-service가 결제 상태 전이를 담당하고 `payment_domain_event_outbox`에 이벤트를 기록한다.
- backend relay는 broker가 없는 전환기 Saga orchestrator 역할을 한다.
- 동일 이벤트가 재처리되어도 consumer별 side effect가 한 번만 실행되도록 `domain_event_consumer_inbox`를 사용한다.
- 예약 확정, 티켓 발급, 알림 발송 실패를 분리해서 추적하고 재시도 또는 수동 복구 대상으로 남긴다.

## 이벤트 계약

공통 envelope 기준:

- `eventId`
- `eventType`
- `eventVersion`
- `occurredAt`
- `producer`
- `aggregateType`
- `aggregateId`
- `dedupeKey`
- `traceId`
- `payload`

필수 이벤트:

- `payment.succeeded.v1`
- `payment.failed.v1`
- `payment.refund.completed.v1`
- `reservation.confirmed.v1`
- `reservation.cancelled.v1`
- `reservation.failed.v1`
- `ticket.issued.v1`
- `ticket.cancelled.v1`
- `notification.send.requested.v1`

## Saga 흐름

현재 v1에서는 broker 대신 backend payment outbox relay가 Saga orchestrator 역할을 한다.

1. payment-service가 결제 성공을 처리한다.
2. payment-service가 `payment.succeeded.v1`을 `payment_domain_event_outbox`에 저장한다.
3. backend relay가 payment outbox를 polling한다.
4. `reservation` consumer가 `domain_event_consumer_inbox`를 선점하고 reservation-service에 결제 이벤트를 전달한다.
5. reservation-service가 예약을 확정하고 `reservation.confirmed.v1`을 `reservation_domain_event_outbox`에 저장한다.
6. `ticket` consumer가 `domain_event_consumer_inbox`를 선점하고 ticket-service에 발권을 요청한다.
7. ticket-service가 티켓을 발급하고 `ticket.issued.v1`을 `ticket_domain_event_outbox`에 저장한다.
8. `notification` consumer가 결제/발권 알림 요청을 생성한다.

전환기 Saga orchestrator는 consumer 실패를 `PaymentDomainEventSagaException`으로 감싸 outbox retry 대상으로 남긴다.
각 consumer side effect는 `domain_event_consumer_inbox`에 독립적으로 기록되므로 이미 성공한 consumer는 재시도 시 건너뛰고, 실패한 consumer부터 다시 시도할 수 있다.
의존 관계가 있는 단계는 앞 단계가 실패하면 실행하지 않는다.

실패/취소/환불 흐름:

- `payment.failed.v1`은 reservation-service의 예약 실패 전이를 먼저 수행하고, 이후 알림/리포팅으로 전파한다.
- `payment.refund.completed.v1`은 reservation-service의 예약 취소 전이를 먼저 수행하고, 이후 ticket-service 티켓 취소, notification, resale offer 후보 발행으로 이어진다.
- `ticket.cancelled.v1`은 티켓 취소 알림과 리포팅 projection의 입력 이벤트가 된다.

## Inbox 멱등성

`domain_event_consumer_inbox` 유니크 키는 `(event_id, consumer_name)`이다.

consumer 이름:

- `reservation`
- `ticket`
- `notification`
- `resale`
- `reporting`

상태:

- `PROCESSING`
- `PROCESSED`
- `FAILED`

규칙:

- 이미 `PROCESSED`인 consumer는 side effect를 다시 실행하지 않는다.
- `FAILED`는 같은 event/consumer 조합에서 재시도 가능 상태로 남긴다.
- consumer 실행 중 예외가 발생하면 last error를 저장하고 outbox item은 retry 대상이 된다.
- Saga orchestrator는 실패한 consumer 이름을 outbox last error에 남겨 운영자가 실패 지점을 추적할 수 있게 한다.
- 실패한 consumer inbox는 `/api/v1/admin/msa-events/inbox?status=FAILED`에서 조회할 수 있다.
- 전환기 relay에서는 특정 consumer 실패가 앞선 consumer의 `PROCESSED` 상태까지 롤백하지 않도록 handler/inbox 트랜잭션을 전체 롤백하지 않는다.

## Outbox 상태

현재 코드 상태명은 아래 기준을 사용한다.

- `PENDING`
- `PROCESSING`
- `PROCESSED`
- `FAILED`
- `DEAD_LETTER`

문서나 외부 broker 용어의 `PUBLISHED`는 현재 전환기 코드의 `PROCESSED`와 같은 완료 의미로 취급한다.

## 보상 정책

결제 성공 후 예약 확정 실패:

- payment outbox item은 `FAILED`로 남기고 retry한다.
- 최대 재시도 초과 시 `DEAD_LETTER`로 전환한다.
- 운영자는 traceId, eventId, paymentRequestId, reservationId를 기준으로 수동 복구 또는 환불을 결정한다.

예약 확정 후 티켓 발급 실패:

- `ticket` consumer inbox는 `FAILED`로 남긴다.
- ticket-service 장애가 복구되면 같은 payment event를 재처리해 발권을 재시도한다.
- 이미 발권된 결제는 ticket-service가 paymentRequestId 기준으로 중복 발권을 막는다.

티켓 발급 후 알림 실패:

- 알림 실패는 핵심 예매 성공을 롤백하지 않는다.
- notification outbox retry와 실패 알림 운영 화면에서 재처리한다.

환불 후 티켓 취소 실패:

- `ticket` consumer inbox가 `FAILED`로 남는다.
- 운영자는 eventId와 ticketNumber를 기준으로 티켓 취소를 재처리한다.

## Fallback

- MSA runtime flag가 꺼져 있으면 기존 monolith adapter가 동일 흐름을 처리한다.
- broker가 도입되기 전까지는 DB polling relay와 internal service API를 함께 사용한다.
- service 간 호출 실패는 outbox retry로 흡수하고, 사용자-facing API의 불필요한 장애 전파를 줄인다.

## 후속 단계

- 실제 broker relay 도입
- reservation/ticket outbox consumer 분리
- consumer별 inbox store 분리
- DLQ 운영 API 추가
- service별 DB/schema 분리 후 direct JOIN 제거
