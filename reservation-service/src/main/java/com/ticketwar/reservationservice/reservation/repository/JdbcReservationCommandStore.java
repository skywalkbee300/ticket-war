package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.domain.SeatStatus;
import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotUpsertRequestDto;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcReservationCommandStore implements ReservationCommandStore {

  private static final String RESERVATION_SELECT =
      """
      SELECT
        r.id AS reservation_id,
        r.user_id,
        r.game_id,
        r.seat_id,
        r.status,
        inventory.status AS seat_status,
        r.hold_expires_at,
        r.confirmed_at,
        r.cancelled_at,
        r.failure_reason,
        r.booking_channel,
        r.booking_audience_type,
        r.price_snapshot,
        r.ticket_type,
        r.delivery_method
      FROM reservations r
      JOIN reservation_seat_inventory inventory ON inventory.seat_id = r.seat_id
      WHERE r.id = :reservationId
      """;

  private final NamedParameterJdbcTemplate jdbcTemplate;

  public JdbcReservationCommandStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Optional<ReservationRecord> findById(Long reservationId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              RESERVATION_SELECT, Map.of("reservationId", reservationId), this::mapReservation));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public Optional<ReservationRecord> findByIdForUpdate(Long reservationId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              RESERVATION_SELECT + " FOR UPDATE",
              Map.of("reservationId", reservationId),
              this::mapReservation));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public ReservationRecord upsertSnapshot(
      ReservationSnapshotUpsertRequestDto request, OffsetDateTime syncedAt) {
    jdbcTemplate.update(
        """
        INSERT INTO reservation_seat_inventory (seat_id, status, updated_at)
        VALUES (:seatId, :seatStatus, :syncedAt)
        ON CONFLICT (seat_id) DO UPDATE SET
          status = CASE
            WHEN EXISTS (
              SELECT 1 FROM reservations
              WHERE id = :reservationId
                AND status IN ('CONFIRMED', 'FAILED', 'CANCELLED', 'EXPIRED')
            ) THEN reservation_seat_inventory.status
            ELSE EXCLUDED.status
          END,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("seatId", request.seatId())
            .addValue("reservationId", request.reservationId())
            .addValue("seatStatus", SeatStatus.from(request.seatStatus()).name())
            .addValue("syncedAt", syncedAt));
    jdbcTemplate.update(
        """
        INSERT INTO reservations (
          id, user_id, game_id, seat_id, status, hold_expires_at, confirmed_at,
          cancelled_at, failure_reason, booking_channel, booking_audience_type,
          price_snapshot, ticket_type, delivery_method, created_at, updated_at
        )
        VALUES (
          :reservationId, :userId, :gameId, :seatId, :status, :holdExpiresAt, :confirmedAt,
          :cancelledAt, :failureReason, :bookingChannel, :bookingAudienceType,
          :priceSnapshot, :ticketType, :deliveryMethod, :syncedAt, :syncedAt
        )
        ON CONFLICT (id) DO UPDATE SET
          user_id = EXCLUDED.user_id,
          game_id = EXCLUDED.game_id,
          seat_id = EXCLUDED.seat_id,
          status = CASE
            WHEN reservations.status IN ('CONFIRMED', 'FAILED', 'CANCELLED', 'EXPIRED')
              THEN reservations.status
            ELSE EXCLUDED.status
          END,
          hold_expires_at = CASE
            WHEN reservations.status IN ('CONFIRMED', 'FAILED', 'CANCELLED', 'EXPIRED')
              THEN reservations.hold_expires_at
            ELSE EXCLUDED.hold_expires_at
          END,
          booking_channel = EXCLUDED.booking_channel,
          booking_audience_type = EXCLUDED.booking_audience_type,
          price_snapshot = EXCLUDED.price_snapshot,
          ticket_type = EXCLUDED.ticket_type,
          delivery_method = EXCLUDED.delivery_method,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("reservationId", request.reservationId())
            .addValue("userId", request.userId())
            .addValue("gameId", request.gameId())
            .addValue("seatId", request.seatId())
            .addValue("status", ReservationStatus.from(request.status()).name())
            .addValue("holdExpiresAt", request.holdExpiresAt())
            .addValue("confirmedAt", request.confirmedAt())
            .addValue("cancelledAt", request.cancelledAt())
            .addValue("failureReason", request.failureReason())
            .addValue("bookingChannel", defaultText(request.bookingChannel(), "ONLINE"))
            .addValue("bookingAudienceType", defaultText(request.bookingAudienceType(), "GENERAL"))
            .addValue("priceSnapshot", request.priceSnapshot())
            .addValue("ticketType", defaultText(request.ticketType(), "ADULT"))
            .addValue("deliveryMethod", defaultText(request.deliveryMethod(), "MOBILE_QR"))
            .addValue("syncedAt", syncedAt));
    return findById(request.reservationId()).orElseThrow();
  }

  @Override
  public ReservationRecord updateReservation(Long reservationId, ReservationUpdateCommand command) {
    jdbcTemplate.update(
        """
        UPDATE reservations
        SET status = :status,
            hold_expires_at = :holdExpiresAt,
            confirmed_at = :confirmedAt,
            cancelled_at = :cancelledAt,
            failure_reason = :failureReason,
            updated_at = :updatedAt
        WHERE id = :reservationId
        """,
        new MapSqlParameterSource()
            .addValue("reservationId", reservationId)
            .addValue("status", command.status().name())
            .addValue("holdExpiresAt", command.holdExpiresAt())
            .addValue("confirmedAt", command.confirmedAt())
            .addValue("cancelledAt", command.cancelledAt())
            .addValue("failureReason", command.failureReason())
            .addValue("updatedAt", command.updatedAt()));
    jdbcTemplate.update(
        """
        UPDATE reservation_seat_inventory
        SET status = :seatStatus, updated_at = :updatedAt
        WHERE seat_id = (SELECT seat_id FROM reservations WHERE id = :reservationId)
        """,
        new MapSqlParameterSource()
            .addValue("reservationId", reservationId)
            .addValue("seatStatus", command.seatStatus())
            .addValue("updatedAt", command.updatedAt()));
    return findById(reservationId).orElseThrow();
  }

  @Override
  public void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      Long reservationId,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt) {
    jdbcTemplate.update(
        """
        INSERT INTO reservation_domain_event_outbox (
          event_id, event_type, event_version, reservation_id, dedupe_key, payload_json,
          status, attempt_count, next_retry_at, created_at, updated_at
        )
        VALUES (
          :eventId, :eventType, :eventVersion, :reservationId, :dedupeKey, :payloadJson,
          'PENDING', 0, :createdAt, :createdAt, :createdAt
        )
        ON CONFLICT (dedupe_key) DO NOTHING
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("eventType", eventType)
            .addValue("eventVersion", eventVersion)
            .addValue("reservationId", reservationId)
            .addValue("dedupeKey", dedupeKey)
            .addValue("payloadJson", payloadJson)
            .addValue("createdAt", createdAt));
  }

  private ReservationRecord mapReservation(ResultSet rs, int rowNum) throws SQLException {
    return new ReservationRecord(
        rs.getLong("reservation_id"),
        rs.getLong("user_id"),
        rs.getLong("game_id"),
        rs.getLong("seat_id"),
        ReservationStatus.from(rs.getString("status")),
        rs.getString("seat_status"),
        rs.getObject("hold_expires_at", OffsetDateTime.class),
        rs.getObject("confirmed_at", OffsetDateTime.class),
        rs.getObject("cancelled_at", OffsetDateTime.class),
        rs.getString("failure_reason"),
        rs.getString("booking_channel"),
        rs.getString("booking_audience_type"),
        nullableInteger(rs, "price_snapshot"),
        rs.getString("ticket_type"),
        rs.getString("delivery_method"));
  }

  private Integer nullableInteger(ResultSet rs, String column) throws SQLException {
    int value = rs.getInt(column);
    return rs.wasNull() ? null : value;
  }

  private String defaultText(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }
}
