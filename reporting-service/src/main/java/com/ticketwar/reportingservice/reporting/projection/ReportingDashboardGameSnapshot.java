package com.ticketwar.reportingservice.reporting.projection;

import com.ticketwar.reportingservice.common.GameStatus;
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
