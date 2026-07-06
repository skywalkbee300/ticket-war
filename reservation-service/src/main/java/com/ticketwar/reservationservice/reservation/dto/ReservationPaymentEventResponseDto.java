package com.ticketwar.reservationservice.reservation.dto;

import java.time.OffsetDateTime;

public record ReservationPaymentEventResponseDto(
    String eventId,
    String eventType,
    String paymentRequestId,
    Long reservationId,
    String status,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    OffsetDateTime respondedAt) {}
