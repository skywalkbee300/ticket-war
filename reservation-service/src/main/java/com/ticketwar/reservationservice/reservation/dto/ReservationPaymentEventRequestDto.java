package com.ticketwar.reservationservice.reservation.dto;

public record ReservationPaymentEventRequestDto(
    String eventId,
    String eventType,
    String paymentRequestId,
    Long paymentId,
    Long reservationId,
    String reason) {}
