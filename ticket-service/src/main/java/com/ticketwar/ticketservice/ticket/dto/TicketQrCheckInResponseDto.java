package com.ticketwar.ticketservice.ticket.dto;

import java.time.OffsetDateTime;

public record TicketQrCheckInResponseDto(
    String ticketNumber,
    boolean verified,
    String status,
    Long gameId,
    Long seatId,
    String gate,
    OffsetDateTime checkedInAt,
    String errorCode) {

  public static TicketQrCheckInResponseDto success(PublicTicketVerifyResponseDto response) {
    return new TicketQrCheckInResponseDto(
        response.ticketNumber(),
        response.verified(),
        response.status(),
        response.gameId(),
        response.seatId(),
        response.gate(),
        response.checkedInAt(),
        null);
  }

  public static TicketQrCheckInResponseDto rejected(String errorCode) {
    return new TicketQrCheckInResponseDto(null, false, null, null, null, null, null, errorCode);
  }
}
