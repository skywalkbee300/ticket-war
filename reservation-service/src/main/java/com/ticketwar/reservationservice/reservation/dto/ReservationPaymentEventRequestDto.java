package com.ticketwar.reservationservice.reservation.dto;

public record ReservationPaymentEventRequestDto(
    String eventId, String eventType, String paymentRequestId, Long reservationId, String reason) {}
