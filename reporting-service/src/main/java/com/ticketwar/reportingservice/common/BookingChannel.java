package com.ticketwar.reportingservice.common;

public enum BookingChannel {
  ONLINE,
  BOX_OFFICE,
  SEASON_TICKET,
  INVITATION,
  ADMIN_HOLD,
  GROUP_BOOKING;

  public static BookingChannel from(String value) {
    if (value == null || value.isBlank()) {
      return ONLINE;
    }
    try {
      return BookingChannel.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException ignored) {
      return ONLINE;
    }
  }
}
