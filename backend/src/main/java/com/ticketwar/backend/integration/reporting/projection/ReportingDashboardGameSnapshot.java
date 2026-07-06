package com.ticketwar.backend.integration.reporting.projection;

import com.ticketwar.backend.game.entity.GameStatus;
import java.time.OffsetDateTime;

public record ReportingDashboardGameSnapshot(
    Long gameId,
    String homeTeam,
    String awayTeam,
    String stadiumName,
    OffsetDateTime startsAt,
    GameStatus status,
    long openMinutesBeforeGame,
    long closeMinutesBeforeGame) {

  public String matchName() {
    return homeTeam + " vs " + awayTeam;
  }
}
