package com.ticketwar.reportingservice.msa.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.ticketwar.reportingservice.reporting.dto.ReportingGameProjectionRequestDto;
import com.ticketwar.reportingservice.reporting.dto.ReportingOperationalProjectionRequestDto;
import com.ticketwar.reportingservice.reporting.dto.ReportingSeatProjectionItemDto;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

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
    if (event.eventType().startsWith("ticket.")) {
      projectTicket(event);
      return;
    }
    if (event.eventType().startsWith("game.")) {
      projectGame(event);
      return;
    }
    throw new IllegalArgumentException("Unsupported reporting event: " + event.eventType());
  }

  private void projectPayment(KafkaDomainEventEnvelope event) {
    String paymentRequestId = text(event.payload(), "paymentRequestId");
    Long gameId = longValue(event.payload(), "gameId");
    Long seatId = longValue(event.payload(), "seatId");
    Integer amount = integerValue(event.payload(), "amount");
    if (paymentRequestId == null || gameId == null || seatId == null || amount == null) {
      throw incompleteEvent(event, "paymentRequestId, gameId, seatId and amount are required");
    }

    jdbcTemplate.update(
        """
        INSERT INTO reporting_payments (
          payment_request_id, provider_transaction_id, status, amount, payment_method_type,
          booking_channel, game_id, seat_id, seat_grade, occurred_at, updated_at
        )
        VALUES (
          :paymentRequestId, :providerTransactionId, :status, :amount, :paymentMethodType,
          :bookingChannel, :gameId, :seatId,
          COALESCE((SELECT seat_grade FROM reporting_seats WHERE seat_id = :seatId), :seatGrade),
          :occurredAt, :occurredAt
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
          seat_grade = EXCLUDED.seat_grade,
          occurred_at = EXCLUDED.occurred_at,
          updated_at = EXCLUDED.updated_at
        WHERE reporting_payments.occurred_at <= EXCLUDED.occurred_at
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
            .addValue("seatGrade", text(event.payload(), "seatGrade"))
            .addValue("occurredAt", occurredAt(event)));
  }

  private void projectReservationSeat(KafkaDomainEventEnvelope event) {
    Long gameId = longValue(event.payload(), "gameId");
    Long seatId = longValue(event.payload(), "seatId");
    if (gameId == null || seatId == null) {
      throw incompleteEvent(event, "gameId and seatId are required");
    }
    jdbcTemplate.update(
        """
        INSERT INTO reporting_seats (
          seat_id, game_id, seat_grade, status, metadata_updated_at, updated_at
        )
        VALUES (
          :seatId, :gameId,
          COALESCE((SELECT seat_grade FROM reporting_seats WHERE seat_id = :seatId), :seatGrade),
          :status, :updatedAt, :updatedAt
        )
        ON CONFLICT (seat_id) DO UPDATE SET
          game_id = EXCLUDED.game_id,
          seat_grade = EXCLUDED.seat_grade,
          status = EXCLUDED.status,
          updated_at = EXCLUDED.updated_at
        WHERE reporting_seats.updated_at <= EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("seatId", seatId)
            .addValue("gameId", gameId)
            .addValue("seatGrade", text(event.payload(), "seatGrade"))
            .addValue("status", reservationSeatStatus(event))
            .addValue("updatedAt", occurredAt(event)));
  }

  private void projectTicket(KafkaDomainEventEnvelope event) {
    String ticketNumber = text(event.payload(), "ticketNumber");
    Long gameId = longValue(event.payload(), "gameId");
    Long seatId = longValue(event.payload(), "seatId");
    if (ticketNumber == null || gameId == null || seatId == null) {
      throw incompleteEvent(event, "ticketNumber, gameId and seatId are required");
    }
    String status = "ticket.cancelled.v1".equals(event.eventType()) ? "CANCELLED" : "ISSUED";
    Long ownerUserId = firstLong(event.payload(), "ownerUserId", "userId", "recipientUserId");
    jdbcTemplate.update(
        """
        INSERT INTO reporting_tickets (
          ticket_number, status, game_id, seat_id, owner_user_id, delivery_method, updated_at
        )
        VALUES (
          :ticketNumber, :status, :gameId, :seatId, :ownerUserId, :deliveryMethod, :updatedAt
        )
        ON CONFLICT (ticket_number) DO UPDATE SET
          status = EXCLUDED.status,
          game_id = EXCLUDED.game_id,
          seat_id = EXCLUDED.seat_id,
          owner_user_id = COALESCE(EXCLUDED.owner_user_id, reporting_tickets.owner_user_id),
          delivery_method = COALESCE(NULLIF(EXCLUDED.delivery_method, 'UNKNOWN'),
            reporting_tickets.delivery_method),
          updated_at = EXCLUDED.updated_at
        WHERE reporting_tickets.updated_at <= EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("ticketNumber", ticketNumber)
            .addValue("status", status)
            .addValue("gameId", gameId)
            .addValue("seatId", seatId)
            .addValue("ownerUserId", ownerUserId)
            .addValue("deliveryMethod", defaultText(event.payload(), "deliveryMethod", "UNKNOWN"))
            .addValue("updatedAt", occurredAt(event)));
  }

  private void projectGame(KafkaDomainEventEnvelope event) {
    Long gameId = longValue(event.payload(), "gameId");
    if (gameId == null) {
      throw incompleteEvent(event, "gameId is required");
    }

    String homeTeam = text(event.payload(), "homeTeam");
    String awayTeam = text(event.payload(), "awayTeam");
    String stadiumName = text(event.payload(), "stadiumName");
    OffsetDateTime startsAt = firstDateTime(event.payload(), "startsAt", "nextStartsAt");
    String status = firstText(event.payload(), "status", "nextStatus");
    if (homeTeam == null || awayTeam == null || stadiumName == null) {
      updateExistingGame(event, gameId, startsAt, status);
      return;
    }
    if (startsAt == null || status == null) {
      throw incompleteEvent(event, "startsAt and status are required for a game snapshot");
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
          open_minutes_before_game = COALESCE(
            EXCLUDED.open_minutes_before_game, reporting_games.open_minutes_before_game),
          close_minutes_before_game = COALESCE(
            EXCLUDED.close_minutes_before_game, reporting_games.close_minutes_before_game),
          updated_at = EXCLUDED.updated_at
        WHERE reporting_games.updated_at <= EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("gameId", gameId)
            .addValue("homeTeam", homeTeam)
            .addValue("awayTeam", awayTeam)
            .addValue("stadiumName", stadiumName)
            .addValue("startsAt", startsAt)
            .addValue("status", status)
            .addValue("openMinutes", longValue(event.payload(), "openMinutesBeforeGame"))
            .addValue("closeMinutes", longValue(event.payload(), "closeMinutesBeforeGame"))
            .addValue("updatedAt", occurredAt(event)));
  }

  private void updateExistingGame(
      KafkaDomainEventEnvelope event, Long gameId, OffsetDateTime startsAt, String status) {
    if (startsAt == null && status == null) {
      throw incompleteEvent(event, "nextStartsAt or nextStatus is required");
    }
    int updated =
        jdbcTemplate.update(
            """
            UPDATE reporting_games
            SET starts_at = COALESCE(:startsAt, starts_at),
                status = COALESCE(:status, status),
                updated_at = :updatedAt
            WHERE game_id = :gameId
              AND updated_at <= :updatedAt
            """,
            new MapSqlParameterSource()
                .addValue("gameId", gameId)
                .addValue("startsAt", startsAt)
                .addValue("status", status)
                .addValue("updatedAt", occurredAt(event)));
    if (updated == 0) {
      Long existing =
          jdbcTemplate.queryForObject(
              "SELECT COUNT(*) FROM reporting_games WHERE game_id = :gameId",
              java.util.Map.of("gameId", gameId),
              Long.class);
      if (existing == null || existing == 0) {
        throw incompleteEvent(event, "full game snapshot is required before applying a change");
      }
    }
  }

  @Transactional
  public void syncGameSnapshot(ReportingGameProjectionRequestDto request) {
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
          open_minutes_before_game = COALESCE(
            EXCLUDED.open_minutes_before_game, reporting_games.open_minutes_before_game),
          close_minutes_before_game = COALESCE(
            EXCLUDED.close_minutes_before_game, reporting_games.close_minutes_before_game),
          updated_at = EXCLUDED.updated_at
        WHERE reporting_games.updated_at <= EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("gameId", request.gameId())
            .addValue("homeTeam", request.homeTeam())
            .addValue("awayTeam", request.awayTeam())
            .addValue("stadiumName", request.stadiumName())
            .addValue("startsAt", request.startsAt())
            .addValue("status", request.status())
            .addValue("openMinutes", request.openMinutesBeforeGame())
            .addValue("closeMinutes", request.closeMinutesBeforeGame())
            .addValue("updatedAt", request.updatedAt()));
  }

  @Transactional
  public void syncSeatSnapshots(List<ReportingSeatProjectionItemDto> seats) {
    SqlParameterSource[] parameters =
        seats.stream()
            .map(
                seat ->
                    new MapSqlParameterSource()
                        .addValue("seatId", seat.seatId())
                        .addValue("gameId", seat.gameId())
                        .addValue("seatGrade", seat.seatGrade())
                        .addValue("status", seat.status())
                        .addValue("updatedAt", seat.updatedAt()))
            .toArray(SqlParameterSource[]::new);
    jdbcTemplate.batchUpdate(
        """
        INSERT INTO reporting_seats (
          seat_id, game_id, seat_grade, status, metadata_updated_at, updated_at
        )
        VALUES (:seatId, :gameId, :seatGrade, :status, :updatedAt, :updatedAt)
        ON CONFLICT (seat_id) DO UPDATE SET
          game_id = EXCLUDED.game_id,
          seat_grade = EXCLUDED.seat_grade,
          metadata_updated_at = EXCLUDED.metadata_updated_at
        WHERE reporting_seats.metadata_updated_at <= EXCLUDED.metadata_updated_at
        """,
        parameters);
  }

  @Transactional
  public void syncOperationalSnapshot(ReportingOperationalProjectionRequestDto request) {
    jdbcTemplate.update(
        """
        INSERT INTO reporting_operational_failures (
          source, failure_count, pending_count, updated_at
        )
        VALUES (:source, :failureCount, :pendingCount, :updatedAt)
        ON CONFLICT (source) DO UPDATE SET
          failure_count = EXCLUDED.failure_count,
          pending_count = EXCLUDED.pending_count,
          updated_at = EXCLUDED.updated_at
        WHERE reporting_operational_failures.updated_at <= EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("source", request.source().trim())
            .addValue("failureCount", request.failureCount())
            .addValue("pendingCount", request.pendingCount())
            .addValue("updatedAt", request.updatedAt()));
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

  private String reservationSeatStatus(KafkaDomainEventEnvelope event) {
    String payloadStatus = text(event.payload(), "seatStatus");
    if (payloadStatus != null) {
      return payloadStatus;
    }
    return "reservation.confirmed.v1".equals(event.eventType()) ? "BOOKED" : "AVAILABLE";
  }

  private IllegalArgumentException incompleteEvent(KafkaDomainEventEnvelope event, String reason) {
    return new IllegalArgumentException(
        "Incomplete reporting event " + event.eventType() + ": " + reason);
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

  private Long firstLong(JsonNode payload, String... fields) {
    for (String field : fields) {
      Long value = longValue(payload, field);
      if (value != null) {
        return value;
      }
    }
    return null;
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

  private OffsetDateTime firstDateTime(JsonNode payload, String... fields) {
    for (String field : fields) {
      OffsetDateTime value = dateTime(payload, field);
      if (value != null) {
        return value;
      }
    }
    return null;
  }

  private String firstText(JsonNode payload, String... fields) {
    for (String field : fields) {
      String value = text(payload, field);
      if (value != null) {
        return value;
      }
    }
    return null;
  }
}
