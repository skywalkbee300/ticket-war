package com.ticketwar.paymentservice.msa.kafka;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class KafkaDomainEventOutboxRepository {

  private final NamedParameterJdbcTemplate jdbcTemplate;
  private final Clock clock;

  public KafkaDomainEventOutboxRepository(NamedParameterJdbcTemplate jdbcTemplate, Clock clock) {
    this.jdbcTemplate = jdbcTemplate;
    this.clock = clock;
  }

  public List<Long> findDueIds(OffsetDateTime now, int limit, long processingTimeoutSeconds) {
    OffsetDateTime processingExpiredAt = now.minusSeconds(Math.max(1, processingTimeoutSeconds));
    return jdbcTemplate.query(
        """
        SELECT id
        FROM payment_domain_event_outbox
        WHERE (
            status IN ('PENDING', 'FAILED')
            AND (next_retry_at IS NULL OR next_retry_at <= :now)
          )
          OR (
            status = 'PROCESSING'
            AND updated_at <= :processingExpiredAt
          )
        ORDER BY created_at ASC, id ASC
        LIMIT :limit
        """,
        new MapSqlParameterSource()
            .addValue("now", now)
            .addValue("processingExpiredAt", processingExpiredAt)
            .addValue("limit", limit),
        (rs, rowNum) -> rs.getLong("id"));
  }

  public Optional<KafkaDomainEventOutboxRecord> findByIdForUpdate(
      Long id, long processingTimeoutSeconds) {
    OffsetDateTime now = OffsetDateTime.now(clock);
    OffsetDateTime processingExpiredAt = now.minusSeconds(Math.max(1, processingTimeoutSeconds));
    List<KafkaDomainEventOutboxRecord> rows =
        jdbcTemplate.query(
            """
            SELECT id, event_id, event_type, event_version, payment_request_id AS aggregate_id,
                   dedupe_key, payload_json, attempt_count, created_at
            FROM payment_domain_event_outbox
            WHERE id = :id
              AND (
                (
                  status IN ('PENDING', 'FAILED')
                  AND (next_retry_at IS NULL OR next_retry_at <= :now)
                )
                OR (
                  status = 'PROCESSING'
                  AND updated_at <= :processingExpiredAt
                )
              )
            FOR UPDATE SKIP LOCKED
            """,
            new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("now", now)
                .addValue("processingExpiredAt", processingExpiredAt),
            (rs, rowNum) ->
                new KafkaDomainEventOutboxRecord(
                    rs.getLong("id"),
                    rs.getString("event_id"),
                    rs.getString("event_type"),
                    rs.getInt("event_version"),
                    rs.getString("aggregate_id"),
                    rs.getString("dedupe_key"),
                    rs.getString("payload_json"),
                    rs.getInt("attempt_count"),
                    rs.getObject("created_at", OffsetDateTime.class)));
    return rows.stream().findFirst();
  }

  public void markProcessing(Long id, OffsetDateTime now) {
    jdbcTemplate.update(
        """
        UPDATE payment_domain_event_outbox
        SET status = 'PROCESSING', updated_at = :now, last_error = NULL
        WHERE id = :id
        """,
        new MapSqlParameterSource().addValue("id", id).addValue("now", now));
  }

  public void markPublished(Long id, OffsetDateTime publishedAt) {
    jdbcTemplate.update(
        """
        UPDATE payment_domain_event_outbox
        SET status = 'PROCESSED',
            processed_at = :publishedAt,
            next_retry_at = NULL,
            last_error = NULL,
            updated_at = :publishedAt
        WHERE id = :id
        """,
        new MapSqlParameterSource().addValue("id", id).addValue("publishedAt", publishedAt));
  }

  public void markFailed(
      KafkaDomainEventOutboxRecord record,
      OffsetDateTime failedAt,
      int maxRetryCount,
      long retryDelaySeconds,
      String failureMessage) {
    int nextAttemptCount = record.attemptCount() == null ? 1 : record.attemptCount() + 1;
    boolean deadLetter = nextAttemptCount >= Math.max(1, maxRetryCount);
    jdbcTemplate.update(
        """
        UPDATE payment_domain_event_outbox
        SET status = :status,
            attempt_count = :attemptCount,
            next_retry_at = :nextRetryAt,
            last_error = :lastError,
            updated_at = :failedAt
        WHERE id = :id
        """,
        new MapSqlParameterSource()
            .addValue("id", record.id())
            .addValue("status", deadLetter ? "DEAD_LETTER" : "FAILED")
            .addValue("attemptCount", nextAttemptCount)
            .addValue(
                "nextRetryAt",
                deadLetter ? null : failedAt.plusSeconds(Math.max(1, retryDelaySeconds)))
            .addValue("lastError", truncate(failureMessage, 500))
            .addValue("failedAt", failedAt));
  }

  private String truncate(String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return "Kafka event relay failed.";
    }
    String normalized = value.trim();
    return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
  }
}
