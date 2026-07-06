package com.ticketwar.ticketservice.ticket.domain;

public enum TicketStatus {
  ISSUED,
  CHECKED_IN,
  CANCELLED;

  public static TicketStatus from(String value) {
    for (TicketStatus status : values()) {
      if (status.name().equalsIgnoreCase(value)) {
        return status;
      }
    }
    throw new IllegalArgumentException("Unsupported ticket status: " + value);
  }
}
