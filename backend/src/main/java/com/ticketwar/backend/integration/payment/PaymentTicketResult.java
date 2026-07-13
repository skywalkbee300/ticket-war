package com.ticketwar.backend.integration.payment;

public record PaymentTicketResult(
    Long ticketId, String ticketNumber, Long reservationId, String status) {}
