package com.ticketwar.ticketservice.ticket.domain;

import java.util.Locale;

public enum TicketGiftStatus {
  PENDING,
  ACCEPTED,
  RETURNED,
  DECLINED,
  REVOKED,
  EXPIRED;

  public static TicketGiftStatus from(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return TicketGiftStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
  }
}
