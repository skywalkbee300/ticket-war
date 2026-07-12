package com.ticketwar.reportingservice.msa.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReportingEventProjectionStore {

  private final NamedParameterJdbcTemplate jdbcTemplate;
  private final Clock clock;

  public ReportingEventProjectionStore(NamedParameterJdbcTemplate jdbcTemplate, Clock clock) {
    this.jdbcTemplate = jdbcTemplate;
    this.clock = clock;
  }

  public void project(KafkaDomainEventEnvelope event) {
    if (event.eventType().startsWith("payment.")) {
      projectPayment(event);
      return;
    }
    if (event.eventType().startsWith("reservation.")) {
      projectReservationSeat(event);
      return;
    }
    if (event.eventType().startsWith("game.")) {
      projectGame(event);
    }
  }

  private void projectPayment(KafkaDomainEventEnvelope event) {
    String paymentRequestId = text(event.payload(), "paymentRequestId");
    Long gameId = longValue(event.payload(), "gameId");
    Long seatId = longValue(event.payload(), "seatId");
    Integer amount = integerValue(event.payload(), "amount");
    if (paymentRequestId == null || gameId == null || seatId == null || amount == null) {
      return;
    }

    jdbcTemplate.update(
        """
        INSERT INTO reporting_payments (
          payment_request_id, provider_transaction_id, status, amount, payment_method_type,
          booking_channel, game_id, seat_id, seat_grade, occurred_at, updated_at
        )
        VALUES (
          :paymentRequestId, :providerTransactionId, :status, :amount, :paymentMethodType,
          :bookingChannel, :gameId, :seatId, :seatGrade, :occurredAt, :occurredAt
        )
        ON CONFLICT (payment_request_id) DO UPDATE SET
          provider_transaction_id = COALESCE(EXCLUDED.provider_transaction_id,
            reporting_payments.provider_transaction_id),
          status = EXCLUDED.status,
          amount = EXCLUDED.amount,
          payment_method_type = COALESCE(NULLIF(EXCLUDED.payment_method_type, 'UNKNOWN'),
            reporting_payments.payment_method_type),
          booking_channel = EXCLUDED.booking_channel,
          game_id = EXCLUDED.game_id,
          seat_id = EXCLUDED.seat_id,
          seat_grade = COALESCE(NULLIF(EXCLUDED.seat_grade, 'B'),
            reporting_payments.seat_grade),
          occurred_at = EXCLUDED.occurred_at,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("paymentRequestId", paymentRequestId)
            .addValue("providerTransactionId", text(event.payload(), "providerTransactionId"))
            .addValue("status", paymentStatus(event))
            .addValue("amount", amount)
            .addValue(
                "paymentMethodType", defaultText(event.payload(), "paymentMethodType", "UNKNOWN"))
            .addValue("bookingChannel", defaultText(event.payload(), "bookingChannel", "ONLINE"))
            .addValue("gameId", gameId)
            .addValue("seatId", seatId)
            .addValue("seatGrade", defaultText(event.payload(), "seatGrade", "B"))
            .addValue("occurredAt", occurredAt(event)));
  }

  private void projectReservationSeat(KafkaDomainEventEnvelope event) {
    Long gameId = longValue(event.payload(), "gameId");
    Long seatId = longValue(event.payload(), "seatId");
    if (gameId == null || seatId == null) {
      return;
    }
    jdbcTemplate.update(
        """
        INSERT INTO reporting_seats (seat_id, game_id, seat_grade, status, updated_at)
        VALUES (:seatId, :gameId, :seatGrade, :status, :updatedAt)
        ON CONFLICT (seat_id) DO UPDATE SET
          game_id = EXCLUDED.game_id,
          seat_grade = COALESCE(NULLIF(EXCLUDED.seat_grade, 'B'), reporting_seats.seat_grade),
          status = EXCLUDED.status,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("seatId", seatId)
            .addValue("gameId", gameId)
            .addValue("seatGrade", defaultText(event.payload(), "seatGrade", "B"))
            .addValue("status", defaultText(event.payload(), "seatStatus", "AVAILABLE"))
            .addValue("updatedAt", occurredAt(event)));
  }

  private void projectGame(KafkaDomainEventEnvelope event) {
    Long gameId = longValue(event.payload(), "gameId");
    String homeTeam = text(event.payload(), "homeTeam");
    String awayTeam = text(event.payload(), "awayTeam");
    String stadiumName = text(event.payload(), "stadiumName");
    OffsetDateTime startsAt = dateTime(event.payload(), "startsAt");
    if (gameId == null
        || homeTeam == null
        || awayTeam == null
        || stadiumName == null
        || startsAt == null) {
      return;
    }
    jdbcTemplate.update(
        """
        INSERT INTO reporting_games (
          game_id, home_team, away_team, stadium_name, starts_at, status,
          open_minutes_before_game, close_minutes_before_game, updated_at
        )
        VALUES (
          :gameId, :homeTeam, :awayTeam, :stadiumName, :startsAt, :status,
          :openMinutes, :closeMinutes, :updatedAt
        )
        ON CONFLICT (game_id) DO UPDATE SET
          home_team = EXCLUDED.home_team,
          away_team = EXCLUDED.away_team,
          stadium_name = EXCLUDED.stadium_name,
          starts_at = EXCLUDED.starts_at,
          status = EXCLUDED.status,
          open_minutes_before_game = EXCLUDED.open_minutes_before_game,
          close_minutes_before_game = EXCLUDED.close_minutes_before_game,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("gameId", gameId)
            .addValue("homeTeam", homeTeam)
            .addValue("awayTeam", awayTeam)
            .addValue("stadiumName", stadiumName)
            .addValue("startsAt", startsAt)
            .addValue("status", defaultText(event.payload(), "status", "SCHEDULED"))
            .addValue("openMinutes", longValue(event.payload(), "openMinutesBeforeGame"))
            .addValue("closeMinutes", longValue(event.payload(), "closeMinutesBeforeGame"))
            .addValue("updatedAt", occurredAt(event)));
  }

  private String paymentStatus(KafkaDomainEventEnvelope event) {
    String payloadStatus = text(event.payload(), "paymentStatus");
    if (payloadStatus != null) {
      return payloadStatus;
    }
    return switch (event.eventType()) {
      case "payment.succeeded.v1" -> "SUCCESS";
      case "payment.failed.v1" -> "FAILED";
      case "payment.refund.completed.v1", "payment.cancelled.v1" -> "CANCELLED";
      default -> "READY";
    };
  }

  private OffsetDateTime occurredAt(KafkaDomainEventEnvelope event) {
    return event.occurredAt() == null ? OffsetDateTime.now(clock) : event.occurredAt();
  }

  private String defaultText(JsonNode payload, String field, String fallback) {
    String value = text(payload, field);
    return value == null ? fallback : value;
  }

  private String text(JsonNode payload, String field) {
    if (payload == null || payload.isNull() || payload.get(field) == null) {
      return null;
    }
    String value = payload.get(field).asText(null);
    return value == null || value.isBlank() ? null : value.trim();
  }

  private Long longValue(JsonNode payload, String field) {
    if (payload == null || payload.isNull() || payload.get(field) == null) {
      return null;
    }
    return payload.get(field).canConvertToLong() ? payload.get(field).asLong() : null;
  }

  private Integer integerValue(JsonNode payload, String field) {
    Long value = longValue(payload, field);
    return value == null ? null : Math.toIntExact(value);
  }

  private OffsetDateTime dateTime(JsonNode payload, String field) {
    String value = text(payload, field);
    if (value == null) {
      return null;
    }
    return OffsetDateTime.parse(value);
  }
}
