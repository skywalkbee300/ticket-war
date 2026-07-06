# MSA Event and DB Boundary v2

이 문서는 MSA 런타임 책임 이관 이후 이벤트 소비 멱등성, Shared DB 접근 축소, 서비스별 schema/DB 분리 준비 기준을 정리한다.

## 목표

- outbox 이벤트를 consumer 단위로 멱등 처리한다.
- 결제 성공/실패/환불 완료 이벤트의 후속 side effect 중복 실행을 막는다.
- Shared DB 직접 참조를 명시된 allowlist로 제한하고, 다음 단계에서 서비스별 schema로 옮길 수 있게 한다.
- broker 도입 전까지는 DB outbox polling과 `domain_event_consumer_inbox`로 최소한의 relay/consumer 경계를 만든다.

## Outbox Relay 기준

- producer는 도메인 상태 변경과 같은 트랜잭션에서 outbox row를 저장한다.
- relay는 `PENDING` 또는 `FAILED` 이벤트만 처리한다.
- 처리 중 실패하면 retry count와 `nextRetryAt`으로 재시도한다.
- 최대 재시도 초과 시 `DEAD_LETTER` 상태로 남겨 운영자가 원인과 payload를 확인할 수 있게 한다.

## Consumer Inbox 기준

`domain_event_consumer_inbox`는 동일 event가 같은 consumer에 두 번 적용되는 것을 막는 전환용 ledger다.

필수 키:

- `event_id`
- `consumer_name`
- `status`
- `dedupe_key`
- `processed_at`

유니크 기준:

- `(event_id, consumer_name)`

현재 적용 consumer:

- `reservation`
- `ticket`
- `notification`
- `resale`

적용 이벤트:

- `payment.succeeded.v1`
- `payment.failed.v1`
- `payment.refund.completed.v1`
- `reservation.confirmed.v1`
- `reservation.cancelled.v1`
- `ticket.issued.v1`
- `ticket.cancelled.v1`

## 결제 성공 후속 흐름

현재 2차 전환에서는 동기 bridge와 outbox relay가 함께 존재한다.

- backend payment API는 MSA runtime flag가 켜진 경우 payment-service로 상태 전이를 위임한다.
- payment-service는 `payment_domain_event_outbox`에 결제 결과 이벤트를 기록한다.
- backend relay/consumer는 outbox payload를 읽고 reservation, ticket, notification, resale consumer별로 inbox를 확인한다.
- 이미 처리된 consumer는 side effect를 다시 실행하지 않는다.
- payment 성공 이벤트는 reservation consumer를 먼저 처리한 뒤 ticket consumer로 발급을 이어간다.

## Shared DB 접근 축소 기준

- `payment-service`는 `payments`, `payment_service_webhook_events`, `payment_domain_event_outbox`를 소유한다.
- `reservation-service`는 `reservations`, `reservation_domain_event_outbox`를 소유한다.
- `ticket-service`는 `tickets`, `ticket_domain_event_outbox`를 소유한다.
- `domain_event_consumer_inbox`는 broker 도입 전 공통 전환 테이블이며, 후속 단계에서 consumer별 inbox store로 분리한다.
- 직접 JOIN은 다음 단계에서 internal API, event payload, read model로 대체한다.

## Service Schema 분리 준비

권장 schema 초안:

- `payment_schema`
- `reservation_schema`
- `ticket_schema`
- `notification_schema`
- `reporting_schema`
- `event_relay_schema`

분리 순서:

1. outbox/inbox 공통 테이블을 `event_relay_schema`로 이동한다.
2. 각 서비스가 소유 테이블만 자기 schema로 이동한다.
3. 허용 참조 테이블은 event payload 또는 read model로 대체한다.
4. shared DB ownership allowlist를 단계적으로 축소한다.

## 후속 이슈

- 실제 broker relay 도입
- consumer별 inbox store 분리
- service schema-separated compose 추가
- Shared DB 접근 allowlist 축소
- Saga/보상 트랜잭션 정책 정리
