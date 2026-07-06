package com.ticketwar.backend.integration.reservationservice;

import java.time.OffsetDateTime;

public record ExternalReservationPaymentEventResponse(
    String eventId,
    String eventType,
    String paymentRequestId,
    Long reservationId,
    String status,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    OffsetDateTime respondedAt) {}
