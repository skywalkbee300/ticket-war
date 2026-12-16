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
  @Override
  public void lockIssuanceKey(String key) {
    jdbcTemplate.queryForObject(
        "SELECT pg_advisory_xact_lock(hashtextextended(:key,0))",
        Map.of("key", key),
        (rs, row) -> 1);
  }

  @Override
  public void rememberCancellation(String key, OffsetDateTime now) {
    jdbcTemplate.update(
        "INSERT INTO ticket_cancellation_ledger(cancellation_key,cancelled_at) VALUES (:key,:now) ON CONFLICT DO NOTHING",
        Map.of("key", key, "now", now));
  }

  @Override
  public boolean wasCancelled(String paymentRequestId, Long reservationId) {
    return Boolean.TRUE.equals(
        jdbcTemplate.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM ticket_cancellation_ledger WHERE cancellation_key IN (:payment,:reservation))",
            Map.of(
                "payment",
                "payment:" + paymentRequestId,
                "reservation",
                "reservation:" + reservationId),
            Boolean.class));
  }

  private static final String TICKET_SELECT =
      """
      SELECT
        t.id AS ticket_id,
        t.reservation_id,
        t.payment_id,
        t.payment_request_id,
        t.ticket_number,
        t.qr_nonce,
        t.status,
        t.user_id,
        t.owner_user_id,
        t.game_id,
        t.seat_id,
        t.delivery_method,
        t.booking_channel,
        t.booking_audience_type,
        t.stadium_name,
        t.home_team,
        t.away_team,
        t.starts_at,
        t.game_status,
        t.game_status_reason,
        t.section,
        t.row_label,
        t.seat_number,
        t.ticket_type,
        t.price_snapshot,
        t.base_price_snapshot,
        t.discount_amount_snapshot,
        t.promotion_code,
        t.promotion_discount_amount,
        t.payment_amount,
        t.issued_at,
        t.checked_in_at,
        t.checked_in_gate,
        t.checked_in_by_admin_id,
        t.cancelled_at
      FROM tickets t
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
  public java.util.List<TicketRecord> findByOwnerUserId(Long userId) {
    return jdbcTemplate.query(
        TICKET_SELECT
            + " WHERE COALESCE(t.owner_user_id, t.user_id) = :userId"
            + " OR EXISTS (SELECT 1 FROM ticket_gifts tg"
            + " WHERE tg.ticket_number = t.ticket_number"
            + " AND tg.to_user_id = :userId AND tg.status = 'PENDING'"
            + " AND (tg.expires_at IS NULL OR tg.expires_at > CURRENT_TIMESTAMP))"
            + " ORDER BY t.issued_at DESC, t.id DESC",
        Map.of("userId", userId),
        this::mapTicket);
  }

  @Override
  public java.util.List<TicketRecord> findByReservationIds(
      java.util.Collection<Long> reservationIds) {
    if (reservationIds == null || reservationIds.isEmpty()) {
      return java.util.List.of();
    }
    return jdbcTemplate.query(
        TICKET_SELECT
            + " WHERE t.reservation_id IN (:reservationIds)"
            + " ORDER BY t.issued_at DESC, t.id DESC",
        Map.of("reservationIds", reservationIds),
        this::mapTicket);
  }

  @Override
  public Optional<TicketRecord> findByPaymentRequestId(String paymentRequestId) {
    return findOne(
        TICKET_SELECT + " WHERE t.payment_request_id = :paymentRequestId",
        Map.of("paymentRequestId", paymentRequestId));
  }

  @Override
  public Optional<TicketRecord> findByPaymentRequestIdForUpdate(String paymentRequestId) {
    return findOne(
        TICKET_SELECT + " WHERE t.payment_request_id = :paymentRequestId FOR UPDATE OF t",
        Map.of("paymentRequestId", paymentRequestId));
  }

  @Override
  public Optional<TicketRecord> findByReservationIdForUpdate(Long reservationId) {
    return findOne(
        TICKET_SELECT + " WHERE t.reservation_id = :reservationId FOR UPDATE OF t",
        Map.of("reservationId", reservationId));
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
            reservation_id, payment_id, payment_request_id, user_id, game_id, seat_id,
            ticket_number, qr_nonce, status, issued_at,
            owner_user_id, booking_channel, booking_audience_type, delivery_method,
            stadium_name, home_team, away_team, starts_at, game_status, game_status_reason,
            section, row_label, seat_number, ticket_type, price_snapshot, base_price_snapshot,
            discount_amount_snapshot, promotion_code, promotion_discount_amount, payment_amount,
            created_at, updated_at
          )
          VALUES (
            :reservationId, :paymentId, :paymentRequestId, :userId, :gameId, :seatId,
            :ticketNumber, :qrNonce, 'ISSUED', :issuedAt,
            :userId, :bookingChannel, :bookingAudienceType, :deliveryMethod,
            :stadiumName, :homeTeam, :awayTeam, :startsAt, :gameStatus, :gameStatusReason,
            :section, :rowLabel, :seatNumber, :ticketType, :priceSnapshot, :basePriceSnapshot,
            :discountAmountSnapshot, :promotionCode, :promotionDiscountAmount, :paymentAmount,
            :issuedAt, :issuedAt
          )
          """,
          new MapSqlParameterSource()
              .addValue("reservationId", candidate.reservationId())
              .addValue("paymentId", candidate.paymentId())
              .addValue("paymentRequestId", candidate.paymentRequestId())
              .addValue("userId", candidate.userId())
              .addValue("gameId", candidate.gameId())
              .addValue("seatId", candidate.seatId())
              .addValue("ticketNumber", ticketNumber)
              .addValue("qrNonce", qrNonce)
              .addValue("issuedAt", issuedAt)
              .addValue("bookingChannel", candidate.bookingChannel())
              .addValue("bookingAudienceType", candidate.bookingAudienceType())
              .addValue("deliveryMethod", candidate.deliveryMethod())
              .addValue("stadiumName", candidate.stadiumName())
              .addValue("homeTeam", candidate.homeTeam())
              .addValue("awayTeam", candidate.awayTeam())
              .addValue("startsAt", candidate.startsAt())
              .addValue("gameStatus", candidate.gameStatus())
              .addValue("gameStatusReason", candidate.gameStatusReason())
              .addValue("section", candidate.section())
              .addValue("rowLabel", candidate.rowLabel())
              .addValue("seatNumber", candidate.seatNumber())
              .addValue("ticketType", candidate.ticketType())
              .addValue("priceSnapshot", candidate.priceSnapshot())
              .addValue("basePriceSnapshot", candidate.basePriceSnapshot())
              .addValue("discountAmountSnapshot", candidate.discountAmountSnapshot())
              .addValue("promotionCode", candidate.promotionCode())
              .addValue("promotionDiscountAmount", candidate.promotionDiscountAmount())
              .addValue("paymentAmount", candidate.paymentAmount()));
    } catch (DataIntegrityViolationException exception) {
      return findByPaymentId(candidate.paymentId()).orElseThrow(() -> exception);
    }
    return findByTicketNumber(ticketNumber).orElseThrow();
  }

  @Override
  public TicketRecord enrichTicketProjection(
      String paymentRequestId, TicketIssueCandidate candidate, OffsetDateTime updatedAt) {
    jdbcTemplate.update(
        """
        UPDATE tickets
        SET stadium_name = COALESCE(:stadiumName, stadium_name),
            home_team = COALESCE(:homeTeam, home_team),
            away_team = COALESCE(:awayTeam, away_team),
            starts_at = COALESCE(:startsAt, starts_at),
            game_status = COALESCE(:gameStatus, game_status),
            game_status_reason = COALESCE(:gameStatusReason, game_status_reason),
            section = COALESCE(:section, section),
            row_label = COALESCE(:rowLabel, row_label),
            seat_number = COALESCE(:seatNumber, seat_number),
            ticket_type = COALESCE(:ticketType, ticket_type),
            price_snapshot = COALESCE(:priceSnapshot, price_snapshot),
            base_price_snapshot = COALESCE(:basePriceSnapshot, base_price_snapshot),
            discount_amount_snapshot =
              COALESCE(:discountAmountSnapshot, discount_amount_snapshot),
            promotion_code = COALESCE(:promotionCode, promotion_code),
            promotion_discount_amount =
              COALESCE(:promotionDiscountAmount, promotion_discount_amount),
            payment_amount = COALESCE(:paymentAmount, payment_amount),
            updated_at = :updatedAt
        WHERE payment_request_id = :paymentRequestId
        """,
        projectionParameters(paymentRequestId, candidate, updatedAt));
    return findByPaymentRequestId(paymentRequestId).orElseThrow();
  }

  @Override
  public TicketRecord transferOwnership(
      String ticketNumber, Long ownerUserId, String qrNonce, OffsetDateTime updatedAt) {
    jdbcTemplate.update(
        """
        UPDATE tickets
        SET owner_user_id = :ownerUserId,
            qr_nonce = :qrNonce,
            updated_at = :updatedAt
        WHERE ticket_number = :ticketNumber
        """,
        new MapSqlParameterSource()
            .addValue("ticketNumber", ticketNumber)
            .addValue("ownerUserId", ownerUserId)
            .addValue("qrNonce", qrNonce)
            .addValue("updatedAt", updatedAt));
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

  private MapSqlParameterSource projectionParameters(
      String paymentRequestId, TicketIssueCandidate candidate, OffsetDateTime updatedAt) {
    return new MapSqlParameterSource()
        .addValue("paymentRequestId", paymentRequestId)
        .addValue("stadiumName", candidate.stadiumName())
        .addValue("homeTeam", candidate.homeTeam())
        .addValue("awayTeam", candidate.awayTeam())
        .addValue("startsAt", candidate.startsAt())
        .addValue("gameStatus", candidate.gameStatus())
        .addValue("gameStatusReason", candidate.gameStatusReason())
        .addValue("section", candidate.section())
        .addValue("rowLabel", candidate.rowLabel())
        .addValue("seatNumber", candidate.seatNumber())
        .addValue("ticketType", candidate.ticketType())
        .addValue("priceSnapshot", candidate.priceSnapshot())
        .addValue("basePriceSnapshot", candidate.basePriceSnapshot())
        .addValue("discountAmountSnapshot", candidate.discountAmountSnapshot())
        .addValue("promotionCode", candidate.promotionCode())
        .addValue("promotionDiscountAmount", candidate.promotionDiscountAmount())
        .addValue("paymentAmount", candidate.paymentAmount())
        .addValue("updatedAt", updatedAt);
  }

  private TicketRecord mapTicket(ResultSet rs, int rowNum) throws SQLException {
    return new TicketRecord(
        rs.getLong("ticket_id"),
        rs.getLong("reservation_id"),
        rs.getLong("payment_id"),
        rs.getString("payment_request_id"),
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
        rs.getString("stadium_name"),
        rs.getString("home_team"),
        rs.getString("away_team"),
        rs.getObject("starts_at", OffsetDateTime.class),
        rs.getString("game_status"),
        rs.getString("game_status_reason"),
        rs.getString("section"),
        rs.getString("row_label"),
        nullableInteger(rs, "seat_number"),
        rs.getString("ticket_type"),
        nullableInteger(rs, "price_snapshot"),
        nullableInteger(rs, "base_price_snapshot"),
        nullableInteger(rs, "discount_amount_snapshot"),
        rs.getString("promotion_code"),
        nullableInteger(rs, "promotion_discount_amount"),
        nullableInteger(rs, "payment_amount"),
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

  private Integer nullableInteger(ResultSet rs, String column) throws SQLException {
    int value = rs.getInt(column);
    return rs.wasNull() ? null : value;
  }
}
