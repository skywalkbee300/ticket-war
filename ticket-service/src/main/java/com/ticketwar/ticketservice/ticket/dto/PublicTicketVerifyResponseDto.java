package com.ticketwar.ticketservice.ticket.dto;

import java.time.OffsetDateTime;

public record PublicTicketVerifyResponseDto(
    String ticketNumber,
    boolean verified,
    String status,
    Long gameId,
    Long seatId,
    String gate,
    OffsetDateTime checkedInAt) {}
