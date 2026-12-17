package com.ticketwar.backend.reservation.service;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public final class BaseballBookingSchedule {
  private BaseballBookingSchedule() {}

  public static OffsetDateTime generalOpenAt(OffsetDateTime startsAt, long leadMinutes) {
    if (leadMinutes != 10080) return startsAt.minusMinutes(leadMinutes);
    return startsAt
        .atZoneSameInstant(ZoneId.of("Asia/Seoul"))
        .toLocalDate()
        .minusDays(7)
        .atTime(11, 0)
        .atZone(ZoneId.of("Asia/Seoul"))
        .toOffsetDateTime();
  }
}
