package com.ticketwar.backend.integration.ticketservice;

import java.time.OffsetDateTime;

public record ExternalTicketOperationResponse(
    Long ticketId,
    String ticketNumber,
    Long reservationId,
    Long paymentId,
    String status,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    OffsetDateTime respondedAt) {}
