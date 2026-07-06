package com.ticketwar.ticketservice.ticket.repository;

import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTicketCommandStore implements TicketCommandStore {

  private static final String TICKET_SELECT =
      """
      SELECT
        t.id AS ticket_id,
        t.reservation_id,
        t.payment_id,
        t.ticket_number,
        t.qr_nonce,
        t.status,
        r.user_id,
        t.owner_user_id,
        r.game_id,
        r.seat_id,
        t.delivery_method,
        t.booking_channel,
        t.booking_audience_type,
        t.issued_at,
        t.checked_in_at,
        t.checked_in_gate,
        t.checked_in_by_admin_id,
        t.cancelled_at
      FROM tickets t
      JOIN reservations r ON r.id = t.reservation_id
      """;

  private final NamedParameterJdbcTemplate jdbcTemplate;

  public JdbcTicketCommandStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Optional<TicketRecord> findByTicketNumber(String ticketNumber) {
    return findOne(
        TICKET_SELECT + " WHERE t.ticket_number = :ticketNumber",
        Map.of("ticketNumber", ticketNumber));
  }

  @Override
  public Optional<TicketRecord> findByTicketNumberForUpdate(String ticketNumber) {
    return findOne(
        TICKET_SELECT + " WHERE t.ticket_number = :ticketNumber FOR UPDATE OF t",
        Map.of("ticketNumber", ticketNumber));
  }

  @Override
  public Optional<TicketRecord> findByPaymentRequestId(String paymentRequestId) {
    return findOne(
        TICKET_SELECT
            + " JOIN payments p ON p.id = t.payment_id WHERE p.payment_request_id = :paymentRequestId",
        Map.of("paymentRequestId", paymentRequestId));
  }

  @Override
  public Optional<TicketRecord> findByPaymentRequestIdForUpdate(String paymentRequestId) {
    return findOne(
        TICKET_SELECT
            + " JOIN payments p ON p.id = t.payment_id WHERE p.payment_request_id = :paymentRequestId FOR UPDATE OF t",
        Map.of("paymentRequestId", paymentRequestId));
  }

  @Override
  public Optional<TicketIssueCandidate> findIssueCandidate(
      String paymentRequestId, Long reservationId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              """
              SELECT
                r.id AS reservation_id,
                p.id AS payment_id,
                r.user_id,
                r.game_id,
                r.seat_id,
                r.delivery_method,
                r.booking_channel,
                r.booking_audience_type
              FROM reservations r
              JOIN payments p ON p.reservation_id = r.id
              WHERE p.payment_request_id = :paymentRequestId
                AND r.id = :reservationId
                AND r.status = 'CONFIRMED'
                AND p.status = 'SUCCESS'
              FOR UPDATE
              """,
              new MapSqlParameterSource()
                  .addValue("paymentRequestId", paymentRequestId)
                  .addValue("reservationId", reservationId),
              this::mapIssueCandidate));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public TicketRecord insertTicket(
      TicketIssueCandidate candidate,
      String ticketNumber,
      String qrNonce,
      OffsetDateTime issuedAt) {
    try {
      jdbcTemplate.update(
          """
          INSERT INTO tickets (
            reservation_id, payment_id, ticket_number, qr_nonce, status, issued_at,
            owner_user_id, booking_channel, booking_audience_type, delivery_method, created_at, updated_at
          )
          VALUES (
            :reservationId, :paymentId, :ticketNumber, :qrNonce, 'ISSUED', :issuedAt,
            :userId, :bookingChannel, :bookingAudienceType, :deliveryMethod, :issuedAt, :issuedAt
          )
          """,
          new MapSqlParameterSource()
              .addValue("reservationId", candidate.reservationId())
              .addValue("paymentId", candidate.paymentId())
              .addValue("ticketNumber", ticketNumber)
              .addValue("qrNonce", qrNonce)
              .addValue("issuedAt", issuedAt)
              .addValue("userId", candidate.userId())
              .addValue("bookingChannel", candidate.bookingChannel())
              .addValue("bookingAudienceType", candidate.bookingAudienceType())
              .addValue("deliveryMethod", candidate.deliveryMethod()));
    } catch (DataIntegrityViolationException exception) {
      return findByPaymentId(candidate.paymentId()).orElseThrow(() -> exception);
    }
    return findByTicketNumber(ticketNumber).orElseThrow();
  }

  @Override
  public TicketRecord updateTicket(String ticketNumber, TicketUpdateCommand command) {
    jdbcTemplate.update(
        """
        UPDATE tickets
        SET status = :status,
            checked_in_at = :checkedInAt,
            checked_in_gate = :checkedInGate,
            checked_in_by_admin_id = :checkedInByAdminId,
            cancelled_at = :cancelledAt,
            updated_at = :updatedAt
        WHERE ticket_number = :ticketNumber
        """,
        new MapSqlParameterSource()
            .addValue("ticketNumber", ticketNumber)
            .addValue("status", command.status().name())
            .addValue("checkedInAt", command.checkedInAt())
            .addValue("checkedInGate", command.checkedInGate())
            .addValue("checkedInByAdminId", command.checkedInByAdminId())
            .addValue("cancelledAt", command.cancelledAt())
            .addValue("updatedAt", command.updatedAt()));
    return findByTicketNumber(ticketNumber).orElseThrow();
  }

  @Override
  public void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      String ticketNumber,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt) {
    jdbcTemplate.update(
        """
        INSERT INTO ticket_domain_event_outbox (
          event_id, event_type, event_version, ticket_number, dedupe_key, payload_json,
          status, attempt_count, next_retry_at, created_at, updated_at
        )
        VALUES (
          :eventId, :eventType, :eventVersion, :ticketNumber, :dedupeKey, :payloadJson,
          'PENDING', 0, :createdAt, :createdAt, :createdAt
        )
        ON CONFLICT (dedupe_key) DO NOTHING
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("eventType", eventType)
            .addValue("eventVersion", eventVersion)
            .addValue("ticketNumber", ticketNumber)
            .addValue("dedupeKey", dedupeKey)
            .addValue("payloadJson", payloadJson)
            .addValue("createdAt", createdAt));
  }

  private Optional<TicketRecord> findOne(String sql, Map<String, ?> parameters) {
    try {
      return Optional.of(jdbcTemplate.queryForObject(sql, parameters, this::mapTicket));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  private Optional<TicketRecord> findByPaymentId(Long paymentId) {
    return findOne(
        TICKET_SELECT + " WHERE t.payment_id = :paymentId", Map.of("paymentId", paymentId));
  }

  private TicketIssueCandidate mapIssueCandidate(ResultSet rs, int rowNum) throws SQLException {
    return new TicketIssueCandidate(
        rs.getLong("reservation_id"),
        rs.getLong("payment_id"),
        rs.getLong("user_id"),
        rs.getLong("game_id"),
        rs.getLong("seat_id"),
        rs.getString("delivery_method"),
        rs.getString("booking_channel"),
        rs.getString("booking_audience_type"));
  }

  private TicketRecord mapTicket(ResultSet rs, int rowNum) throws SQLException {
    return new TicketRecord(
        rs.getLong("ticket_id"),
        rs.getLong("reservation_id"),
        rs.getLong("payment_id"),
        rs.getString("ticket_number"),
        rs.getString("qr_nonce"),
        TicketStatus.from(rs.getString("status")),
        rs.getLong("user_id"),
        nullableLong(rs, "owner_user_id"),
        rs.getLong("game_id"),
        rs.getLong("seat_id"),
        rs.getString("delivery_method"),
        rs.getString("booking_channel"),
        rs.getString("booking_audience_type"),
        rs.getObject("issued_at", OffsetDateTime.class),
        rs.getObject("checked_in_at", OffsetDateTime.class),
        rs.getString("checked_in_gate"),
        nullableLong(rs, "checked_in_by_admin_id"),
        rs.getObject("cancelled_at", OffsetDateTime.class));
  }

  private Long nullableLong(ResultSet rs, String column) throws SQLException {
    long value = rs.getLong(column);
    return rs.wasNull() ? null : value;
  }
}
