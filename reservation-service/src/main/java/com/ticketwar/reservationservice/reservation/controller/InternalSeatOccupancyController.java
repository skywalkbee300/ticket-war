package com.ticketwar.reservationservice.reservation.controller;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/reservations/games")
public class InternalSeatOccupancyController {
  private final NamedParameterJdbcTemplate jdbc;
  private final Clock clock;

  public InternalSeatOccupancyController(NamedParameterJdbcTemplate jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  public record Occupancy(
      Long seatId,
      String status,
      boolean heldByMe,
      Long holdReservationId,
      OffsetDateTime holdExpiresAt) {}

  @GetMapping("/{gameId}/seats")
  public List<Occupancy> get(
      @PathVariable Long gameId, @RequestParam(required = false) Long userId) {
    return jdbc.query(
        """
        SELECT c.seat_id,
          CASE WHEN i.status IN ('BOOKED','ADMIN_HELD') THEN i.status WHEN h.id IS NOT NULL THEN 'HELD'
            WHEN i.status='HELD' THEN 'AVAILABLE' ELSE i.status END AS status,
          COALESCE(h.user_id=:user,false) AS held_by_me,
          CASE WHEN h.user_id=:user THEN h.id END AS hold_id,
          CASE WHEN h.user_id=:user THEN h.hold_expires_at END AS hold_expires_at
        FROM reservation_seat_catalog c JOIN reservation_seat_inventory i ON i.seat_id=c.seat_id
        LEFT JOIN LATERAL (
          SELECT r.id,r.user_id,r.hold_expires_at FROM reservations r
          WHERE r.seat_id=c.seat_id AND r.status IN ('HOLDING','PAYMENT_PENDING') AND r.hold_expires_at>:now
          ORDER BY r.id DESC LIMIT 1
        ) h ON true WHERE c.game_id=:game ORDER BY c.seat_id
        """,
        new MapSqlParameterSource()
            .addValue("user", userId, java.sql.Types.BIGINT)
            .addValue("game", gameId)
            .addValue("now", OffsetDateTime.now(clock)),
        (rs, row) ->
            new Occupancy(
                rs.getLong("seat_id"),
                rs.getString("status"),
                rs.getBoolean("held_by_me"),
                rs.getObject("hold_id", Long.class),
                rs.getObject("hold_expires_at", OffsetDateTime.class)));
  }
}
