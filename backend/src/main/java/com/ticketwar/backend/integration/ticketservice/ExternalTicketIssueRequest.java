package com.ticketwar.backend.integration.ticketservice;

public record ExternalTicketIssueRequest(
    String eventId, String paymentRequestId, Long reservationId, String reason) {}
