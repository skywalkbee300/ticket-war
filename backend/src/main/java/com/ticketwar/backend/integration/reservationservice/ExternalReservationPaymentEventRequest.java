package com.ticketwar.backend.integration.reservationservice;

public record ExternalReservationPaymentEventRequest(
    String eventId, String eventType, String paymentRequestId, Long reservationId, String reason) {}
