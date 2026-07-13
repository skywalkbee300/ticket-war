package com.ticketwar.backend.ticket.service;

import java.time.OffsetDateTime;

public record TicketHistoryProjection(
    Long reservationId,
    String ticketNumber,
    String status,
    OffsetDateTime issuedAt,
    OffsetDateTime checkedInAt,
    OffsetDateTime cancelledAt) {}
