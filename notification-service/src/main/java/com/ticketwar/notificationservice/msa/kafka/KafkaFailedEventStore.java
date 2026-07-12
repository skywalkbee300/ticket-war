package com.ticketwar.notificationservice.msa.kafka;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class KafkaFailedEventStore {

  private static final String CONSUMER_NAME = "notification-service";
  private static final String INVALID_EVENT_TYPE = "invalid.kafka.message.v1";

  private final NamedParameterJdbcTemplate jdbcTemplate;
  private final Clock clock;
  private final long reprocessingTimeoutSeconds;

  public KafkaFailedEventStore(
      NamedParameterJdbcTemplate jdbcTemplate,
      Clock clock,
      @Value("${app.msa.kafka.failed-event.reprocessing-timeout-seconds:300}")
          long reprocessingTimeoutSeconds) {
    this.jdbcTemplate = jdbcTemplate;
    this.clock = clock;
    this.reprocessingTimeoutSeconds = Math.max(1, reprocessingTimeoutSeconds);
  }

  @Transactional
  public boolean recordFailure(
      KafkaDomainEventEnvelope event, String rawMessage, String failureMessage) {
    return upsertFailure(event, rawMessage, failureMessage);
  }

  @Transactional
  public boolean recordUnparseableFailure(String rawMessage, String failureMessage) {
    String normalizedMessage = normalizeRawMessage(rawMessage);
    String fingerprint =
        UUID.nameUUIDFromBytes(normalizedMessage.getBytes(StandardCharsets.UTF_8))
            .toString()
            .replace("-", "");
    KafkaDomainEventEnvelope syntheticEvent =
        new KafkaDomainEventEnvelope(
            "invalid_" + fingerprint,
            INVALID_EVENT_TYPE,
            1,
            OffsetDateTime.now(clock),
            "unknown",
            "KAFKA_MESSAGE",
            fingerprint,
            "invalid:" + fingerprint,
            null,
            JsonNodeFactory.instance.objectNode());
    return upsertFailure(syntheticEvent, normalizedMessage, failureMessage);
  }

  private boolean upsertFailure(
      KafkaDomainEventEnvelope event, String rawMessage, String failureMessage) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    Integer failureCount =
        jdbcTemplate.queryForObject(
            """
        INSERT INTO domain_event_failed_events (
          event_id, event_type, event_version, aggregate_type, aggregate_id, dedupe_key,
          consumer_name, status, trace_id, payload_json, raw_message, error_message,
          failure_count, retry_count, last_failed_at, created_at, updated_at
        )
        VALUES (
          :eventId, :eventType, :eventVersion, :aggregateType, :aggregateId, :dedupeKey,
          :consumerName, 'FAILED', :traceId, CAST(:payloadJson AS jsonb), :rawMessage,
          :errorMessage, 1, 0, :now, :now, :now
        )
        ON CONFLICT (event_id, consumer_name)
        DO UPDATE SET
          event_type = EXCLUDED.event_type,
          event_version = EXCLUDED.event_version,
          aggregate_type = EXCLUDED.aggregate_type,
          aggregate_id = EXCLUDED.aggregate_id,
          dedupe_key = EXCLUDED.dedupe_key,
          status = CASE
            WHEN domain_event_failed_events.status = 'REPROCESSING' THEN 'REPROCESSING'
            ELSE 'FAILED'
          END,
          trace_id = EXCLUDED.trace_id,
          payload_json = EXCLUDED.payload_json,
          raw_message = EXCLUDED.raw_message,
          error_message = EXCLUDED.error_message,
          failure_count = domain_event_failed_events.failure_count + 1,
          last_failed_at = EXCLUDED.last_failed_at,
          updated_at = EXCLUDED.updated_at
        RETURNING failure_count
        """,
            params(event)
                .addValue("payloadJson", payloadJson(event))
                .addValue("rawMessage", normalizeRawMessage(rawMessage))
                .addValue("errorMessage", truncate(failureMessage, 1000))
                .addValue("now", now),
            Integer.class);
    return failureCount != null && failureCount == 1;
  }

  public List<KafkaFailedEventRecord> findAll(KafkaFailedEventStatus status, int limit) {
    return jdbcTemplate.query(
        """
        SELECT id, event_id, event_type, event_version, aggregate_type, aggregate_id, dedupe_key,
               consumer_name, status, trace_id, payload_json::text AS payload_json, raw_message,
               error_message, failure_count, retry_count, last_failed_at, last_retried_at,
               resolved_at, created_at, updated_at
        FROM domain_event_failed_events
        WHERE consumer_name = :consumerName
          AND (:status IS NULL OR status = :status)
        ORDER BY updated_at DESC, id DESC
        LIMIT :limit
        """,
        new MapSqlParameterSource()
            .addValue("consumerName", CONSUMER_NAME)
            .addValue("status", status == null ? null : status.name())
            .addValue("limit", normalizeLimit(limit)),
        (rs, rowNum) ->
            new KafkaFailedEventRecord(
                rs.getLong("id"),
                rs.getString("event_id"),
                rs.getString("event_type"),
                rs.getInt("event_version"),
                rs.getString("aggregate_type"),
                rs.getString("aggregate_id"),
                rs.getString("dedupe_key"),
                rs.getString("consumer_name"),
                KafkaFailedEventStatus.valueOf(rs.getString("status")),
                rs.getString("trace_id"),
                rs.getString("payload_json"),
                rs.getString("raw_message"),
                rs.getString("error_message"),
                rs.getInt("failure_count"),
                rs.getInt("retry_count"),
                rs.getObject("last_failed_at", OffsetDateTime.class),
                rs.getObject("last_retried_at", OffsetDateTime.class),
                rs.getObject("resolved_at", OffsetDateTime.class),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)));
  }

  public Optional<KafkaFailedEventRecord> findById(Long id) {
    List<KafkaFailedEventRecord> rows =
        jdbcTemplate.query(
            """
            SELECT id, event_id, event_type, event_version, aggregate_type, aggregate_id, dedupe_key,
                   consumer_name, status, trace_id, payload_json::text AS payload_json, raw_message,
                   error_message, failure_count, retry_count, last_failed_at, last_retried_at,
                   resolved_at, created_at, updated_at
            FROM domain_event_failed_events
            WHERE id = :id AND consumer_name = :consumerName
            """,
            new MapSqlParameterSource().addValue("id", id).addValue("consumerName", CONSUMER_NAME),
            (rs, rowNum) ->
                new KafkaFailedEventRecord(
                    rs.getLong("id"),
                    rs.getString("event_id"),
                    rs.getString("event_type"),
                    rs.getInt("event_version"),
                    rs.getString("aggregate_type"),
                    rs.getString("aggregate_id"),
                    rs.getString("dedupe_key"),
                    rs.getString("consumer_name"),
                    KafkaFailedEventStatus.valueOf(rs.getString("status")),
                    rs.getString("trace_id"),
                    rs.getString("payload_json"),
                    rs.getString("raw_message"),
                    rs.getString("error_message"),
                    rs.getInt("failure_count"),
                    rs.getInt("retry_count"),
                    rs.getObject("last_failed_at", OffsetDateTime.class),
                    rs.getObject("last_retried_at", OffsetDateTime.class),
                    rs.getObject("resolved_at", OffsetDateTime.class),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("updated_at", OffsetDateTime.class)));
    return rows.stream().findFirst();
  }

  @Transactional
  public boolean markReprocessing(Long id) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    OffsetDateTime expiredAt = now.minusSeconds(reprocessingTimeoutSeconds);
    return jdbcTemplate.update(
            """
            UPDATE domain_event_failed_events
            SET status = 'REPROCESSING', retry_count = retry_count + 1,
                last_retried_at = :now, updated_at = :now
            WHERE id = :id
              AND consumer_name = :consumerName
              AND (
                status = 'FAILED'
                OR (status = 'REPROCESSING' AND updated_at <= :expiredAt)
              )
            """,
            new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("consumerName", CONSUMER_NAME)
                .addValue("expiredAt", expiredAt)
                .addValue("now", now))
        == 1;
  }

  @Transactional
  public void markResolved(Long id) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    jdbcTemplate.update(
        """
        UPDATE domain_event_failed_events
        SET status = 'RESOLVED', resolved_at = :now, updated_at = :now
        WHERE id = :id
          AND consumer_name = :consumerName
          AND status IN ('FAILED', 'REPROCESSING')
        """,
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("consumerName", CONSUMER_NAME)
            .addValue("now", now));
  }

  @Transactional
  public void resolveByEventId(String eventId) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    jdbcTemplate.update(
        """
        UPDATE domain_event_failed_events
        SET status = 'RESOLVED', resolved_at = :now, updated_at = :now
        WHERE event_id = :eventId
          AND consumer_name = :consumerName
          AND status IN ('FAILED', 'REPROCESSING')
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("consumerName", CONSUMER_NAME)
            .addValue("now", now));
  }

  @Transactional
  public void markRetryFailed(Long id, String failureMessage) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    jdbcTemplate.update(
        """
        UPDATE domain_event_failed_events
        SET status = 'FAILED', error_message = :errorMessage,
            last_failed_at = :now, updated_at = :now
        WHERE id = :id
          AND consumer_name = :consumerName
          AND status = 'REPROCESSING'
        """,
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("consumerName", CONSUMER_NAME)
            .addValue("errorMessage", truncate(failureMessage, 1000))
            .addValue("now", now));
  }

  private MapSqlParameterSource params(KafkaDomainEventEnvelope event) {
    return new MapSqlParameterSource()
        .addValue("eventId", event.eventId())
        .addValue("eventType", event.eventType())
        .addValue("eventVersion", event.eventVersion() == null ? 1 : event.eventVersion())
        .addValue("aggregateType", event.aggregateType())
        .addValue("aggregateId", event.aggregateId())
        .addValue("dedupeKey", event.dedupeKey())
        .addValue("consumerName", CONSUMER_NAME)
        .addValue("traceId", event.traceId());
  }

  private String payloadJson(KafkaDomainEventEnvelope event) {
    return event.payload() == null || event.payload().isNull() ? "{}" : event.payload().toString();
  }

  private int normalizeLimit(int limit) {
    if (limit < 1) {
      return 1;
    }
    return Math.min(limit, 200);
  }

  private String normalizeRawMessage(String rawMessage) {
    return rawMessage == null || rawMessage.isBlank() ? "{}" : rawMessage;
  }

  private String truncate(String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return "Kafka event processing failed.";
    }
    String normalized = value.trim();
    return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
  }
}
