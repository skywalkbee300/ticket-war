package com.ticketwar.ticketservice.ticket.dto;

import java.time.OffsetDateTime;

public record TicketProjectionResponseDto(
    Long reservationId,
    String ticketNumber,
    String status,
    OffsetDateTime issuedAt,
    OffsetDateTime checkedInAt,
    OffsetDateTime cancelledAt) {}
