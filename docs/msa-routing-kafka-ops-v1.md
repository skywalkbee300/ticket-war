# MSA Routing/Kafka Operations v1

## Scope

This package moves one production-safe public route to its owning service and closes the Kafka
operations gaps left by the first broker cutover.

## Gateway cutover

- `/api/v1/admin/reports/ops/**` is authenticated by the backend JWT boundary through nginx
  `auth_request` and then routed directly to reporting-service.
- The gateway replaces client-supplied identity headers with the authenticated user ID and role.
- reporting-service enforces read, operational write, and settlement write roles independently.
- Payment, reservation, and ticket public commands remain behind the backend BFF until their public
  DTO and authorization contracts are owned by each service.
- Removing `docker-compose.gateway-cutover.yml` restores the backend-only public route profile.

## Dead-letter topic

Each Kafka consumer keeps the existing database failed-event record and also uses a bounded Spring
Kafka error handler when `MSA_KAFKA_DLT_ENABLED=true`.

1. The listener retries with `MSA_KAFKA_DLT_RETRY_BACKOFF_MS` and
   `MSA_KAFKA_DLT_MAX_RETRIES`.
2. An event that still fails is published to `<source-topic><MSA_KAFKA_DLT_TOPIC_SUFFIX>`; the
   default suffix is `.dead-letter.v1`, matching `docs/msa-kafka-topics-v2.json`.
3. The database failed-event remains the canonical manual-recovery record and preserves the raw
   event, trace ID, error and retry history.
4. Replaying a DLT message must use the failed-event retry API or an audited broker replay process;
   do not publish it blindly to the source topic.

## Operations API

`GET /api/v1/admin/msa/kafka` requires `OPS_ADMIN`, `SUPER_ADMIN`, or `AUDITOR` and returns:

- failed events from reservation, ticket, notification, and reporting consumers;
- services that could not be queried, without hiding successful partial results;
- committed/latest offsets and total lag for configured consumer groups.

`POST /api/v1/admin/msa/kafka/failed-events/{serviceName}/{failedEventId}/retry` requires
`OPS_ADMIN` or `SUPER_ADMIN`. The service name is allowlisted from configuration and each request
uses that service's scoped internal token.

The backend publishes `ticketwar.msa.kafka.consumer.lag` with a `group` tag. Lag collection failure
is returned as unavailable state rather than breaking booking traffic.

## Rollback

1. Set `MSA_KAFKA_DLT_ENABLED=false` to return to database-only failed-event recovery.
2. Set `MSA_KAFKA_OPS_ENABLED=false` to stop broker lag and service aggregation calls.
3. Remove the gateway cutover overlay to restore all public APIs to the backend BFF.
4. Preserve DLT topics and failed-event rows until the incident review is complete.
