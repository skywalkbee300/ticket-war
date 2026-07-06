package com.ticketwar.ticketservice.ticket.dto;

public record TicketIssueRequestDto(
    String eventId, String paymentRequestId, Long reservationId, String reason) {}
