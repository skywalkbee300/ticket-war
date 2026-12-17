package com.ticketwar.backend.game.service;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

public interface SeatOccupancyPort {
  Optional<Map<Long, Occupancy>> find(Long gameId, Long userId);

  record Occupancy(
      Long seatId,
      String status,
      boolean heldByMe,
      Long holdReservationId,
      OffsetDateTime holdExpiresAt) {}
}
