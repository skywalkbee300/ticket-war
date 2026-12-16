package com.ticketwar.paymentservice.saga;

import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcPaymentSagaStore implements PaymentSagaStore {

  private static final String SELECT = "SELECT * FROM payment_sagas";
  private final NamedParameterJdbcTemplate jdbcTemplate;

  public JdbcPaymentSagaStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public void start(PaymentRecord payment, OffsetDateTime now) {
    jdbcTemplate.update(
        """
        INSERT INTO payment_sagas (
          payment_request_id, reservation_id, user_id, game_id, seat_id, status, current_step,
          started_at, updated_at
        ) VALUES (
          :paymentRequestId, :reservationId, :userId, :gameId, :seatId,
          'WAITING_RESERVATION', 'RESERVATION_CONFIRM', :now, :now
        ) ON CONFLICT (payment_request_id) DO NOTHING
        """,
        new MapSqlParameterSource()
            .addValue("paymentRequestId", payment.paymentRequestId())
            .addValue("reservationId", payment.reservationId())
            .addValue("userId", payment.userId())
            .addValue("gameId", payment.gameId())
            .addValue("seatId", payment.seatId())
            .addValue("now", now));
  }

  @Override
  public Optional<PaymentSagaRecord> findByPaymentRequestId(String paymentRequestId) {
    return findOne(
        SELECT + " WHERE payment_request_id = :value", Map.of("value", paymentRequestId));
  }

  @Override
  public Optional<PaymentSagaRecord> findByReservationId(Long reservationId) {
    return findOne(SELECT + " WHERE reservation_id = :value", Map.of("value", reservationId));
  }

  @Override
  public List<PaymentSagaRecord> findRecent(PaymentSagaStatus status, int limit) {
    String statusClause = status == null ? "" : " WHERE status = :status";
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("status", status == null ? null : status.name())
            .addValue("limit", limit);
    return jdbcTemplate.query(
        SELECT + statusClause + " ORDER BY updated_at DESC, id DESC LIMIT :limit",
        params,
        this::map);
  }

  @Override
  public List<PaymentSagaRecord> findStaleActive(OffsetDateTime staleBefore, int limit) {
    return jdbcTemplate.query(
        SELECT
            + " WHERE status IN ('WAITING_RESERVATION', 'WAITING_TICKET', 'COMPENSATING')"
            + " AND updated_at < :staleBefore ORDER BY updated_at, id LIMIT :limit FOR UPDATE SKIP LOCKED",
        new MapSqlParameterSource().addValue("staleBefore", staleBefore).addValue("limit", limit),
        this::map);
  }

  @Override
  public boolean claimEvent(
      String eventId, String eventType, String payloadJson, OffsetDateTime now, String leaseToken) {
    return jdbcTemplate.update(
            """
            INSERT INTO payment_saga_events (
              event_id, event_type, status, payload_json, received_at, updated_at, lease_token
            ) VALUES (:eventId, :eventType, 'PROCESSING', :payload, :now, :now, :lease)
            ON CONFLICT (event_id) DO UPDATE
            SET status = 'PROCESSING', error_message = NULL, updated_at = EXCLUDED.updated_at, lease_token = EXCLUDED.lease_token
            WHERE payment_saga_events.status = 'FAILED'
               OR (payment_saga_events.status = 'PROCESSING' AND payment_saga_events.updated_at <= :staleBefore)
            """,
            new MapSqlParameterSource()
                .addValue("eventId", eventId)
                .addValue("eventType", eventType)
                .addValue("payload", payloadJson)
                .addValue("lease", leaseToken)
                .addValue("staleBefore", now.minusSeconds(300))
                .addValue("now", now))
        == 1;
  }

  @Override
  public boolean claimRetry(String eventId, OffsetDateTime now, String leaseToken) {
    return jdbcTemplate.update(
            """
            UPDATE payment_saga_events
            SET status = 'PROCESSING', error_message = NULL, updated_at = :now, lease_token = :lease
            WHERE event_id = :eventId AND (status = 'FAILED' OR (status = 'PROCESSING' AND updated_at <= :staleBefore))
            """,
            Map.of(
                "eventId",
                eventId,
                "now",
                now,
                "lease",
                leaseToken,
                "staleBefore",
                now.minusSeconds(300)))
        == 1;
  }

  @Override
  public void markEventProcessed(
      String eventId, String paymentRequestId, OffsetDateTime now, String leaseToken) {
    updateEvent(eventId, paymentRequestId, "PROCESSED", null, now, leaseToken);
  }

  @Override
  public void markEventFailed(
      String eventId,
      String paymentRequestId,
      String error,
      OffsetDateTime now,
      String leaseToken) {
    updateEvent(eventId, paymentRequestId, "FAILED", error, now, leaseToken);
  }

  private void updateEvent(
      String eventId,
      String paymentRequestId,
      String status,
      String error,
      OffsetDateTime now,
      String leaseToken) {
    jdbcTemplate.update(
        """
        UPDATE payment_saga_events
        SET payment_request_id = :paymentRequestId, status = :status, error_message = :error,
            processed_at = CASE WHEN :status = 'PROCESSED' THEN :now ELSE processed_at END,
            updated_at = :now
        WHERE event_id = :eventId AND lease_token = :lease AND status = 'PROCESSING'
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("lease", leaseToken)
            .addValue("paymentRequestId", paymentRequestId)
            .addValue("status", status)
            .addValue("error", truncate(error))
            .addValue("now", now));
  }

  @Override
  public boolean isEventProcessed(String eventId) {
    return Boolean.TRUE.equals(
        jdbcTemplate.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM payment_saga_events WHERE event_id=:event AND status='PROCESSED')",
            Map.of("event", eventId),
            Boolean.class));
  }

  @Override
  public void markWaitingTicket(
      String paymentRequestId,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now) {
    updateState(
        paymentRequestId,
        PaymentSagaStatus.WAITING_TICKET,
        "TICKET_ISSUE",
        null,
        null,
        eventId,
        eventType,
        payload,
        now,
        false);
  }

  @Override
  public void markCompleted(
      String paymentRequestId,
      String ticketNumber,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now) {
    jdbcTemplate.update(
        """
        UPDATE payment_sagas SET status = 'COMPLETED', current_step = 'COMPLETED',
          ticket_number = :ticketNumber, last_event_id = :eventId, last_event_type = :eventType,
          last_event_payload = :payload, failure_service = NULL, failure_reason = NULL,
          completed_at = :now, updated_at = :now
        WHERE payment_request_id = :paymentRequestId
          AND status IN ('WAITING_RESERVATION', 'WAITING_TICKET', 'MANUAL_REQUIRED')
        """,
        new MapSqlParameterSource()
            .addValue("paymentRequestId", paymentRequestId)
            .addValue("ticketNumber", ticketNumber)
            .addValue("eventId", eventId)
            .addValue("eventType", eventType)
            .addValue("payload", payload)
            .addValue("now", now));
  }

  @Override
  public void markCompensating(
      String paymentRequestId,
      String failureService,
      String reason,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now) {
    updateState(
        paymentRequestId,
        PaymentSagaStatus.COMPENSATING,
        "PAYMENT_REFUND",
        failureService,
        reason,
        eventId,
        eventType,
        payload,
        now,
        true);
  }

  @Override
  public void markCompensated(String paymentRequestId, OffsetDateTime now) {
    jdbcTemplate.update(
        """
        UPDATE payment_sagas SET status = 'COMPENSATED', current_step = 'COMPENSATED',
          compensation_count = compensation_count + 1, compensated_at = COALESCE(compensated_at, :now),
          updated_at = :now WHERE payment_request_id = :paymentRequestId AND status <> 'COMPENSATED'
        """,
        Map.of("paymentRequestId", paymentRequestId, "now", now));
  }

  @Override
  public void markManualRequired(
      String paymentRequestId,
      String failureService,
      String reason,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now) {
    jdbcTemplate.update(
        """
        UPDATE payment_sagas SET status = 'MANUAL_REQUIRED', current_step = 'MANUAL_RECOVERY',
          failure_service = :failureService, failure_reason = :reason,
          last_event_id = COALESCE(:eventId, last_event_id),
          last_event_type = COALESCE(:eventType, last_event_type),
          last_event_payload = COALESCE(:payload, last_event_payload),
          retry_count = retry_count + 1, updated_at = :now
        WHERE payment_request_id = :paymentRequestId AND status NOT IN ('COMPLETED', 'COMPENSATED')
        """,
        new MapSqlParameterSource()
            .addValue("paymentRequestId", paymentRequestId)
            .addValue("failureService", failureService)
            .addValue("reason", truncate(reason))
            .addValue("eventId", eventId)
            .addValue("eventType", eventType)
            .addValue("payload", payload)
            .addValue("now", now));
  }

  private void updateState(
      String paymentRequestId,
      PaymentSagaStatus status,
      String step,
      String failureService,
      String reason,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now,
      boolean includeCompleted) {
    String condition =
        includeCompleted
            ? "status NOT IN ('COMPENSATING', 'COMPENSATED')"
            : "status IN ('WAITING_RESERVATION', 'MANUAL_REQUIRED')";
    jdbcTemplate.update(
        "UPDATE payment_sagas SET status = :status, current_step = :step, last_event_id = :eventId, "
            + "last_event_type = :eventType, last_event_payload = :payload, failure_service = :failureService, "
            + "failure_reason = :reason, updated_at = :now WHERE payment_request_id = :paymentRequestId AND "
            + condition,
        new MapSqlParameterSource()
            .addValue("paymentRequestId", paymentRequestId)
            .addValue("status", status.name())
            .addValue("step", step)
            .addValue("eventId", eventId)
            .addValue("eventType", eventType)
            .addValue("payload", payload)
            .addValue("failureService", failureService)
            .addValue("reason", truncate(reason))
            .addValue("now", now));
  }

  private Optional<PaymentSagaRecord> findOne(String sql, Map<String, ?> params) {
    try {
      return Optional.ofNullable(jdbcTemplate.queryForObject(sql, params, this::map));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  private PaymentSagaRecord map(ResultSet rs, int rowNum) throws SQLException {
    return new PaymentSagaRecord(
        rs.getLong("id"),
        rs.getString("payment_request_id"),
        rs.getLong("reservation_id"),
        rs.getLong("user_id"),
        rs.getLong("game_id"),
        rs.getLong("seat_id"),
        rs.getString("ticket_number"),
        PaymentSagaStatus.valueOf(rs.getString("status")),
        rs.getString("current_step"),
        rs.getString("last_event_id"),
        rs.getString("last_event_type"),
        rs.getString("last_event_payload"),
        rs.getString("failure_service"),
        rs.getString("failure_reason"),
        rs.getInt("retry_count"),
        rs.getInt("compensation_count"),
        rs.getObject("started_at", OffsetDateTime.class),
        rs.getObject("updated_at", OffsetDateTime.class),
        rs.getObject("completed_at", OffsetDateTime.class),
        rs.getObject("compensated_at", OffsetDateTime.class));
  }

  private String truncate(String value) {
    return value == null || value.length() <= 1000 ? value : value.substring(0, 1000);
  }
}
