# Kafka 운영 안정성/장애복구 v1

## 목표

Kafka 기반 MSA 컷오버 이후 이벤트 처리 실패, 중복, 지연 상황을 운영자가 추적하고 복구할 수 있게 한다. 이번 단계는 운영 Kafka 클러스터 튜닝이 아니라 애플리케이션 레벨의 DLQ, 수동 재처리, metric, Runbook 기준을 만든다.

여기서 DLQ는 Kafka의 별도 dead-letter topic이 아니라 DB 기반 failed-event 복구 큐다. broker DLQ topic 운영은 후속 범위다.

## DLQ/failed event 저장소

consumer side effect 처리 실패는 `domain_event_consumer_inbox`의 `FAILED` 상태와 별개로 `domain_event_failed_events`에 저장한다.

`domain_event_consumer_inbox`는 멱등 ledger다. 동일 `event_id`와 `consumer_name` 조합이 이미 성공 처리됐는지 판단한다.

`domain_event_failed_events`는 운영 복구 큐다. 실패한 이벤트의 원문, payload, traceId, 실패 사유, 실패 횟수, 수동 재처리 횟수를 보관한다.

각 서비스는 자신의 고정 `consumer_name`으로만 실패 이벤트를 조회하고 상태를 변경한다. shared DB mode에서도 다른 서비스의 실패 이벤트를 조회하거나 재처리할 수 없다.

저장 필드 기준은 다음과 같다.

- `event_id`: 이벤트 고유 ID
- `event_type`: `payment.succeeded.v1` 같은 계약 이벤트 타입
- `aggregate_type`, `aggregate_id`: 장애가 걸린 도메인 대상
- `consumer_name`: 실패한 consumer 서비스
- `status`: `FAILED`, `REPROCESSING`, `RESOLVED`
- `trace_id`: 서비스 간 추적 ID
- `payload_json`: 이벤트 payload
- `raw_message`: 수동 재처리에 사용하는 잘리지 않은 Kafka 원문 메시지
- `error_message`: 마지막 실패 사유
- `failure_count`: 실패 누적 횟수
- `retry_count`: 수동 재처리 시도 횟수

중복 이벤트는 DLQ에 쌓지 않는다. 이미 `PROCESSED` 된 이벤트 또는 아직 유효한 `PROCESSING` 이벤트는 inbox 멱등 처리 기준으로 skip하고 `ticketwar.msa.kafka.consumer.duplicate` metric만 증가시킨다.

역직렬화할 수 없는 원문이나 필수 envelope 필드가 없는 poison message는 원문 해시로 만든 synthetic event ID와 `invalid.kafka.message.v1` 타입으로 저장한다. 동일 원문은 하나의 failed event로 합쳐지고 `failure_count`만 증가한다.

## 수동 재처리 API

각 consumer 서비스는 동일한 internal API를 제공한다.

- `GET /internal/kafka/failed-events?status=FAILED&limit=50`
- `GET /internal/kafka/failed-events/{failedEventId}`
- `POST /internal/kafka/failed-events/{failedEventId}/retry`

이 API는 외부 사용자 API가 아니다. 각 서비스의 internal service token을 `X-Internal-Service-Token` 헤더로 전달해야 하며 gateway에서 `/internal/**`를 공개하지 않는다. 원문 payload에 운영 데이터가 포함될 수 있으므로 응답을 일반 로그에 남기지 않는다.

`status`는 `FAILED`, `REPROCESSING`, `RESOLVED`만 허용한다. 잘못된 status는 400, 존재하지 않는 failed event 조회/재처리는 404를 반환한다.

재처리 흐름은 다음과 같다.

1. 운영자가 failed event를 조회한다.
2. payload, raw message, traceId, errorMessage를 확인한다.
3. 재처리 가능하다고 판단되면 retry API를 호출한다.
4. 서비스는 상태를 `REPROCESSING`으로 바꾸고 저장된 `raw_message`를 같은 consumer로 다시 전달한다.
5. 성공하면 `RESOLVED`, 실패하면 다시 `FAILED`로 돌아간다.

Kafka listener의 자동 retry가 진행 중일 때 수동 재처리를 겹쳐 실행하지 않는다. failed event 상태 전이는 하나의 요청만 `FAILED`에서 `REPROCESSING`으로 바꿀 수 있도록 조건부 갱신하며, 재처리 도중 발생한 실패 기록은 작업이 끝날 때까지 `REPROCESSING` 상태를 유지한다. 프로세스 종료로 고착된 `REPROCESSING` lease는 `app.msa.kafka.failed-event.reprocessing-timeout-seconds` 이후 다시 획득할 수 있다.

자동 Kafka 재시도 또는 중복 전달에서 inbox가 이미 `PROCESSED`로 확인되면 해당 failed event도 `RESOLVED`로 보정한다.

재처리 금지/주의 케이스는 다음과 같다.

- 이미 PG 환불 또는 관리자 보정이 끝난 이벤트
- 같은 aggregate에 대해 더 최신 보상 이벤트가 처리된 경우
- payload 자체가 잘못되어 재처리해도 같은 장애가 반복될 경우
- 수동 DB 보정이 먼저 필요한 경우

## Metric 기준

애플리케이션은 Micrometer metric을 기록한다.

Consumer metric:

- `ticketwar.msa.kafka.consumer.processed`
- `ticketwar.msa.kafka.consumer.failed`
- `ticketwar.msa.kafka.consumer.duplicate`
- `ticketwar.msa.kafka.consumer.failed_event.recorded`
- `ticketwar.msa.kafka.consumer.retry`

Producer relay metric:

- `ticketwar.msa.kafka.outbox.published`
- `ticketwar.msa.kafka.outbox.failed`
- `ticketwar.msa.kafka.outbox.relay.duration`
- `ticketwar.msa.kafka.outbox.lag.seconds`

`consumer lag`는 Kafka broker/group 기준으로 확인한다. 애플리케이션 metric에서는 처리 성공/실패/중복과 outbox lag를 제공하고, 실제 group lag는 운영 환경에서 Kafka exporter, `kafka-consumer-groups`, Prometheus exporter 중 하나로 확인한다.

권장 경보 기준 초안:

- consumer failed 증가가 5분 이상 지속되면 장애 확인
- failed event recorded는 동일 이벤트의 최초 복구 큐 등록 건수로 해석
- consumer duplicate가 급증하면 producer 재전송 또는 consumer offset 이상 여부 확인
- outbox lag가 계속 증가하면 Kafka publish 또는 broker 상태 확인
- Kafka consumer lag가 줄지 않으면 해당 consumer DB/API 병목 또는 poison message 확인

## Runbook

### Kafka publish 실패

1. producer 서비스의 `ticketwar.msa.kafka.outbox.failed` 증가 여부를 확인한다.
2. outbox table의 `FAILED` 또는 `DEAD_LETTER` 이벤트를 확인한다.
3. Kafka broker health와 topic 존재 여부를 확인한다.
4. broker 복구 후 relay scheduler가 자동 재시도하는지 확인한다.
5. `DEAD_LETTER` 상태는 운영자가 payload와 실패 사유를 확인한 뒤 별도 보정한다.

### Consumer 처리 실패

1. 실패한 서비스의 `GET /internal/kafka/failed-events?status=FAILED`를 호출한다.
2. `eventType`, `aggregateId`, `traceId`, `errorMessage`를 확인한다.
3. 결제 성공 후 예약 확정 실패라면 reservation-service failed event를 우선 확인한다.
4. 예약 확정 후 티켓 발급 실패라면 ticket-service failed event를 우선 확인한다.
5. 원인이 일시 장애라면 retry API로 재처리한다.
6. 데이터 보정이 필요한 경우 먼저 보정 후 재처리한다.

### 중복 이벤트

1. `ticketwar.msa.kafka.consumer.duplicate` 증가를 확인한다.
2. inbox에서 같은 `event_id`, `consumer_name` 조합의 상태를 확인한다.
3. `PROCESSED`라면 정상 skip이다.
4. `PROCESSING`이 오래 유지되면 `app.msa.kafka.consumer.processing-timeout-seconds` 이후 재처리 대상이 된다.

### Consumer lag 증가

1. Kafka group lag를 확인한다.
2. 특정 consumer만 lag가 높다면 해당 서비스의 DB/API 병목을 확인한다.
3. 모든 consumer lag가 높다면 broker 또는 topic partition 병목을 확인한다.
4. failed event가 같이 증가하면 poison message 가능성을 먼저 확인한다.

## 후속 범위

이번 v1은 애플리케이션 레벨의 DLQ/재처리/metric/Runbook이다. 다음 단계에서 다룰 수 있는 항목은 다음과 같다.

- Kafka exporter/Grafana dashboard
- 운영자 프론트 UI
- DLQ topic 별도 운영
- consumer lag 자동 수집
- Saga 보상 트랜잭션 운영 UI
- broker partition/rebalance 튜닝
