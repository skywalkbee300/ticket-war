package com.ticketwar.backend.ticket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "ticket_check_in_events")
public class TicketCheckInEvent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(length = 80)
  private String ticketNumber;

  @Column private Long gameId;

  @Column private Long seatId;

  @Column(length = 80)
  private String gate;

  @Column private Long adminId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private TicketCheckInResult result;

  @Column(length = 80)
  private String failureCode;

  @Column(length = 255)
  private String message;

  @Column(nullable = false)
  private OffsetDateTime checkedAt;

  protected TicketCheckInEvent() {}

  public static TicketCheckInEvent create(
      String ticketNumber,
      Long gameId,
      Long seatId,
      String gate,
      Long adminId,
      TicketCheckInResult result,
      String failureCode,
      String message,
      OffsetDateTime checkedAt) {
    TicketCheckInEvent event = new TicketCheckInEvent();
    event.ticketNumber = normalize(ticketNumber, 80);
    event.gameId = gameId;
    event.seatId = seatId;
    event.gate = normalize(gate, 80);
    event.adminId = adminId;
    event.result = result;
    event.failureCode = normalize(failureCode, 80);
    event.message = normalize(message, 255);
    event.checkedAt = checkedAt;
    return event;
  }

  public Long getId() {
    return id;
  }

  public String getTicketNumber() {
    return ticketNumber;
  }

  public Long getGameId() {
    return gameId;
  }

  public Long getSeatId() {
    return seatId;
  }

  public String getGate() {
    return gate;
  }

  public Long getAdminId() {
    return adminId;
  }

  public TicketCheckInResult getResult() {
    return result;
  }

  public String getFailureCode() {
    return failureCode;
  }

  public String getMessage() {
    return message;
  }

  public OffsetDateTime getCheckedAt() {
    return checkedAt;
  }

  private static String normalize(String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String normalized = value.trim();
    return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
  }
}
