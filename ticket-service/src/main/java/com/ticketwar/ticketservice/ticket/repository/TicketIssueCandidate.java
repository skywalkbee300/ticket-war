package com.ticketwar.ticketservice.ticket.repository;

public record TicketIssueCandidate(
    Long reservationId,
    Long paymentId,
    String paymentRequestId,
    Long userId,
    Long gameId,
    Long seatId,
    String deliveryMethod,
    String bookingChannel,
    String bookingAudienceType) {}
