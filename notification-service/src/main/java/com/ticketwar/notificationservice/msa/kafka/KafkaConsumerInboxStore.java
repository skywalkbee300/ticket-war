package com.ticketwar.notificationservice.msa.kafka;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class KafkaConsumerInboxStore {

  private final NamedParameterJdbcTemplate jdbcTemplate;
  private final Clock clock;
  private final long processingTimeoutSeconds;

  public KafkaConsumerInboxStore(
      NamedParameterJdbcTemplate jdbcTemplate,
      Clock clock,
      @Value("${app.msa.kafka.consumer.processing-timeout-seconds:300}")
          long processingTimeoutSeconds) {
    this.jdbcTemplate = jdbcTemplate;
    this.clock = clock;
    this.processingTimeoutSeconds = Math.max(1, processingTimeoutSeconds);
  }

  @Transactional
  public boolean start(KafkaDomainEventEnvelope event, String consumerName) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    int inserted =
        jdbcTemplate.update(
            """
            INSERT INTO domain_event_consumer_inbox (
              event_id, event_type, event_version, dedupe_key, consumer_name,
              status, created_at, updated_at
            )
            VALUES (
              :eventId, :eventType, :eventVersion, :dedupeKey, :consumerName,
              'PROCESSING', :now, :now
            )
            ON CONFLICT (event_id, consumer_name) DO NOTHING
            """,
            params(event, consumerName).addValue("now", now));
    if (inserted == 1) {
      return true;
    }

    List<InboxLease> leases =
        jdbcTemplate.query(
            """
            SELECT status, updated_at
            FROM domain_event_consumer_inbox
            WHERE event_id = :eventId AND consumer_name = :consumerName
            FOR UPDATE
            """,
            params(event, consumerName),
            (rs, rowNum) ->
                new InboxLease(
                    rs.getString("status"), rs.getObject("updated_at", OffsetDateTime.class)));
    if (leases.isEmpty()) {
      return false;
    }
    InboxLease lease = leases.get(0);
    String status = lease.status();
    if (KafkaConsumerInboxStatus.PROCESSED.name().equals(status)) {
      return false;
    }
    if (KafkaConsumerInboxStatus.PROCESSING.name().equals(status)
        && !isProcessingExpired(lease.updatedAt(), now)) {
      return false;
    }

    jdbcTemplate.update(
        """
        UPDATE domain_event_consumer_inbox
        SET status = 'PROCESSING', last_error = NULL, updated_at = :now
        WHERE event_id = :eventId AND consumer_name = :consumerName
        """,
        params(event, consumerName).addValue("now", now));
    return true;
  }

  public void markProcessed(KafkaDomainEventEnvelope event, String consumerName) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    jdbcTemplate.update(
        """
        UPDATE domain_event_consumer_inbox
        SET status = 'PROCESSED', last_error = NULL, processed_at = :now, updated_at = :now
        WHERE event_id = :eventId AND consumer_name = :consumerName
        """,
        params(event, consumerName).addValue("now", now));
  }

  public void markFailed(
      KafkaDomainEventEnvelope event, String consumerName, String failureMessage) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    jdbcTemplate.update(
        """
        UPDATE domain_event_consumer_inbox
        SET status = 'FAILED', last_error = :lastError, updated_at = :now
        WHERE event_id = :eventId AND consumer_name = :consumerName
        """,
        params(event, consumerName)
            .addValue("lastError", truncate(failureMessage, 500))
            .addValue("now", now));
  }

  public boolean isProcessed(String eventId, String consumerName) {
    Boolean processed =
        jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
              SELECT 1
              FROM domain_event_consumer_inbox
              WHERE event_id = :eventId
                AND consumer_name = :consumerName
                AND status = 'PROCESSED'
            )
            """,
            new MapSqlParameterSource()
                .addValue("eventId", eventId)
                .addValue("consumerName", consumerName),
            Boolean.class);
    return Boolean.TRUE.equals(processed);
  }

  private boolean isProcessingExpired(OffsetDateTime updatedAt, OffsetDateTime now) {
    return updatedAt != null && !updatedAt.plusSeconds(processingTimeoutSeconds).isAfter(now);
  }

  private MapSqlParameterSource params(KafkaDomainEventEnvelope event, String consumerName) {
    return new MapSqlParameterSource()
        .addValue("eventId", event.eventId())
        .addValue("eventType", event.eventType())
        .addValue("eventVersion", event.eventVersion() == null ? 1 : event.eventVersion())
        .addValue("dedupeKey", event.dedupeKey())
        .addValue("consumerName", consumerName);
  }

  private record InboxLease(String status, OffsetDateTime updatedAt) {}

  private String truncate(String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return "Kafka consumer failed.";
    }
    String normalized = value.trim();
    return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
  }
}
