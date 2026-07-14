package com.ticketwar.backend.integration.ticketservice;

import java.time.OffsetDateTime;

public record ExternalTicketHistoryProjection(
    Long reservationId,
    String ticketNumber,
    String status,
    OffsetDateTime issuedAt,
    OffsetDateTime checkedInAt,
    OffsetDateTime cancelledAt) {}
