package com.ticketwar.backend.membership.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class MembershipSeasonTest {
  @Test
  void unscopedAndMismatchedPlansAreRejected() {
    org.junit.jupiter.api.Assertions.assertFalse(MembershipSeason.teamPlan("PRESALE_BASIC"));
    org.junit.jupiter.api.Assertions.assertFalse(
        MembershipSeason.teamPlan("SEASON_TICKET_MEMBERSHIP"));
    org.junit.jupiter.api.Assertions.assertThrows(
        IllegalArgumentException.class,
        () ->
            com.ticketwar.backend.membership.entity.MembershipPlan.createForTeam(
                "PRESALE_BASIC",
                "공통 상품",
                "",
                0,
                365,
                true,
                com.ticketwar.backend.membership.entity.MembershipTeam.LG));
    org.junit.jupiter.api.Assertions.assertThrows(
        IllegalArgumentException.class,
        () ->
            com.ticketwar.backend.membership.entity.MembershipPlan.createForTeam(
                "LG_PRESALE_BASIC", "구단 상품", "", 0, 365, true, null));
  }

  @Test
  void seasonUsesKoreaYearAtUtcYearBoundary() {
    var season =
        MembershipSeason.current(
            Clock.fixed(Instant.parse("2027-12-31T15:00:00Z"), ZoneOffset.UTC));
    assertEquals(2028, season.year());
    assertEquals(
        366, java.time.temporal.ChronoUnit.DAYS.between(season.startsAt(), season.endsAt()));
    assertEquals("2028-01-01T00:00+09:00", season.startsAt().toString());
  }
}
