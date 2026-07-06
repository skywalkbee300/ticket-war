package com.ticketwar.reportingservice.common;

public enum GameStatus {
  SCHEDULED,
  OPEN,
  CLOSED,
  CANCELED,
  POSTPONED;

  public static GameStatus from(String value) {
    if (value == null || value.isBlank()) {
      return SCHEDULED;
    }
    try {
      return GameStatus.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException ignored) {
      return SCHEDULED;
    }
  }
}
