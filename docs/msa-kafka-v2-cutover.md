# MSA Kafka 기반 v2 전환 패키지

## 목표

기존 DB outbox와 internal REST 기반 MSA 전환 구조에 Kafka broker를 추가하여, 결제/예약/티켓 도메인 이벤트를 비동기 relay하고 notification/reporting 서비스가 consumer inbox 기준으로 멱등 소비할 수 있게 한다.

## Kafka Broker

로컬 compose는 `apache/kafka:3.9.1` KRaft 단일 노드 broker를 사용한다.

- bootstrap servers: `kafka:9092`
- host port: `${KAFKA_PORT:-9092}`
- local env: `KAFKA_BOOTSTRAP_SERVERS=kafka:9092`
- topic auto creation: local 전환 편의를 위해 활성화

## Topic 계약

| Topic | Producer | Consumer | 목적 |
| --- | --- | --- | --- |
| `payment.events.v1` | payment-service | reservation-service, ticket-service, notification-service, reporting-service | 결제 성공/실패/환불 완료 이벤트 |
| `reservation.events.v1` | reservation-service | ticket-service, notification-service, reporting-service | 예약 확정/취소/실패/만료 이벤트 |
| `ticket.events.v1` | ticket-service | notification-service, reporting-service | 티켓 발급/취소 이벤트 |
| `notification.commands.v1` | backend 또는 도메인 서비스 | notification-service | 명시적 알림 요청 이벤트 |
| `reporting.events.v1` | backend 또는 도메인 서비스 | reporting-service | 리포팅 projection 갱신 요청 이벤트 |

상세 topic 정의는 `docs/msa-kafka-topics-v2.json`에 둔다.

## Producer Relay

payment-service, reservation-service, ticket-service는 각자의 domain outbox를 polling하여 Kafka로 발행한다.

- payment-service: `payment_domain_event_outbox` -> `payment.events.v1`
- reservation-service: `reservation_domain_event_outbox` -> `reservation.events.v1`
- ticket-service: `ticket_domain_event_outbox` -> `ticket.events.v1`

Relay는 기본적으로 비활성화되어 있으며, 다음 env로 켠다.

- `MSA_KAFKA_RELAY_ENABLED=true`
- `MSA_KAFKA_RELAY_POLL_MS=5000`
- `MSA_KAFKA_RELAY_BATCH_SIZE=100`
- `MSA_KAFKA_RELAY_MAX_RETRY_COUNT=5`
- `MSA_KAFKA_RELAY_RETRY_DELAY_SECONDS=60`
- `MSA_KAFKA_RELAY_PROCESSING_TIMEOUT_SECONDS=300`

Relay 성공 시 outbox 상태를 `PROCESSED`로 전환하고, 실패 시 `FAILED` 또는 `DEAD_LETTER`로 전환한다. Kafka 장애 시 이벤트는 outbox에 남기 때문에 핵심 도메인 트랜잭션과 broker 장애가 직접 결합되지 않는다.

Relay worker가 이벤트를 `PROCESSING`으로 잡은 뒤 프로세스가 종료될 수 있으므로, `MSA_KAFKA_RELAY_PROCESSING_TIMEOUT_SECONDS`를 넘긴 stale `PROCESSING` outbox는 다시 relay 대상으로 본다.

## Consumer Inbox

reservation-service, ticket-service, notification-service, reporting-service는 Kafka 메시지를 받은 뒤 `domain_event_consumer_inbox`에 `(event_id, consumer_name)` 기준으로 선점 기록을 남긴다.

- 이미 `PROCESSED`인 이벤트는 무시한다.
- 이미 `PROCESSING`인 이벤트는 중복 처리를 피하기 위해 기본적으로 무시한다.
- 단, `MSA_KAFKA_CONSUMER_PROCESSING_TIMEOUT_SECONDS`를 넘긴 stale `PROCESSING` 이벤트는 consumer crash 또는 비정상 종료로 보고 lease를 다시 잡아 재처리한다.
- `FAILED` 이벤트는 Kafka redelivery 또는 수동 재처리 시 다시 처리할 수 있다.

reservation-service는 payment event를 기존 `ReservationOperationService`로 연결해 예약 확정/실패/취소를 처리한다. ticket-service는 reservation confirmed event로 티켓을 발급하고, reservation cancellation/expiration/failure event는 `reservationId` 기준으로, payment refund completed event는 `paymentRequestId` 기준으로 티켓을 취소한다. notification-service는 이벤트를 기존 `UserNotificationService`로 연결해 사용자 알림을 생성한다. reporting-service는 v2 cutover의 첫 단계로 이벤트 수신과 멱등 기록을 보장하고, projection materialization은 후속 고도화에서 확장한다.

## Event Envelope

Kafka 메시지는 기존 `docs/msa-event-contracts-v1.json`의 common envelope를 따른다.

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

`eventId`와 `eventType`이 없는 메시지는 inbox 멱등 처리가 불가능하므로 consumer에서 실패 처리한다.

## Saga/DLQ 운영 기준

이번 패키지는 Kafka relay와 inbox 기반 consumer 멱등성까지를 코드로 반영한다. 완전한 운영형 Saga는 다음 단계에서 아래 기준으로 확장한다.

- payment success event는 reservation confirm을 트리거한다.
- reservation confirmed event는 ticket issue를 트리거한다.
- reservation cancel/failed/expired event와 payment refund completed event는 ticket cancel을 트리거한다.
- consumer 실패는 inbox `FAILED` 상태와 outbox `DEAD_LETTER` 상태로 추적한다.
- 보상 트랜잭션은 결제 취소/환불, 예약 취소, 티켓 취소 순서로 설계한다.
- DLQ topic은 `*.dead-letter.v1` 패턴을 사용한다.
- 관리자 수동 재처리 UI는 outbox/inbox 실패 목록을 기준으로 만든다.

## Gateway/DB 경계

Kafka 도입 후에도 사용자-facing API route는 당장 backend facade와 gateway 정책을 유지한다. DB는 아직 shared DB mode가 기본이며, schema-separated mode와 service DB 분리는 `docs/msa-db-ownership-split-v1.md`와 후속 DB cutover 이슈를 따른다.

## 로컬 실행 메모

기본 로컬 실행에서는 relay/consumer를 꺼 두어 기존 개발 흐름이 깨지지 않게 한다.

Kafka event flow를 시험하려면 다음 env를 켠다.

- `MSA_KAFKA_RELAY_ENABLED=true`
- `MSA_KAFKA_RELAY_PROCESSING_TIMEOUT_SECONDS=300`
- `MSA_KAFKA_CONSUMER_ENABLED=true`
- `MSA_KAFKA_CONSUMER_PROCESSING_TIMEOUT_SECONDS=300`

그 후 compose를 재기동한다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

## 완료 기준

- docker compose에 Kafka broker가 포함된다.
- payment/reservation/ticket-service가 Kafka relay producer를 가진다.
- reservation/ticket/notification/reporting-service가 Kafka consumer와 inbox 멱등 처리를 가진다.
- Kafka topic/env 계약이 문서와 preflight에 반영된다.
- 기존 relay/consumer는 env flag off 상태에서 기존 흐름을 깨지 않는다.
