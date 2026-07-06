package com.ticketwar.ticketservice.ticket.dto;

import java.time.OffsetDateTime;

public record TicketOperationResponseDto(
    Long ticketId,
    String ticketNumber,
    Long reservationId,
    Long paymentId,
    String status,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    OffsetDateTime respondedAt) {}
