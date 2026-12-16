package com.ticketwar.backend.integration.reservationservice;

import java.time.OffsetDateTime;
import java.util.List;

public final class SeasonSeatContract {
  private SeasonSeatContract() {}

  public record Identity(
      Long seatId,
      Long gameId,
      String homeTeam,
      int seasonYear,
      OffsetDateTime startsAt,
      String stadiumName,
      String section,
      String rowLabel,
      int seatNumber,
      int price,
      String status,
      String awayTeam,
      String gameStatus,
      String gameStatusReason) {}

  public record Catalog(List<Identity> seats) {}

  public record Owner(Long seatId, Long userId) {}

  public record FixedSeat(
      Long subscriptionId,
      Long userId,
      String homeTeam,
      int seasonYear,
      String stadiumName,
      String section,
      String rowLabel,
      int seatNumber) {}

  public record Assignment(FixedSeat fixedSeat) {}
}
