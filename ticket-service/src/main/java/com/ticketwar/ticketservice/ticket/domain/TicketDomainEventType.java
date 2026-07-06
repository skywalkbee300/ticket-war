package com.ticketwar.ticketservice.ticket.domain;

public enum TicketDomainEventType {
  TICKET_ISSUED("ticket.issued.v1", 1),
  TICKET_CANCELLED("ticket.cancelled.v1", 1),
  TICKET_CHECKED_IN("ticket.checked-in.v1", 1);

  private final String eventType;
  private final int version;

  TicketDomainEventType(String eventType, int version) {
    this.eventType = eventType;
    this.version = version;
  }

  public String eventType() {
    return eventType;
  }

  public int version() {
    return version;
  }
}
