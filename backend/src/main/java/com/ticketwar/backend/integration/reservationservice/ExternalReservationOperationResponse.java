package com.ticketwar.backend.integration.reservationservice;

import java.time.OffsetDateTime;

public record ExternalReservationOperationResponse(
    Long reservationId,
    Long seatId,
    String status,
    String seatStatus,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    OffsetDateTime respondedAt) {}
