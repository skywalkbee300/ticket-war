package com.ticketwar.backend.membership.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public record MembershipSeason(int year, OffsetDateTime startsAt, OffsetDateTime endsAt) {
  private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

  public static MembershipSeason current(Clock clock) {
    int year = LocalDate.now(clock.withZone(ZONE)).getYear();
    return new MembershipSeason(
        year,
        LocalDate.of(year, 1, 1).atStartOfDay(ZONE).toOffsetDateTime(),
        LocalDate.of(year + 1, 1, 1).atStartOfDay(ZONE).toOffsetDateTime());
  }

  public static int yearOf(OffsetDateTime value) {
    return value.atZoneSameInstant(ZONE).getYear();
  }

  public static boolean teamPlan(String code) {
    return java.util.Arrays.stream(com.ticketwar.backend.membership.entity.MembershipTeam.values())
        .anyMatch(
            team ->
                (team.name() + "_PRESALE_BASIC").equals(code)
                    || (team.name() + "_SEASON_TICKET_MEMBERSHIP").equals(code));
  }
}
