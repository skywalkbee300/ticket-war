package com.ticketwar.backend.integration.ticketservice;

public record ExternalTicketIssueRequest(
    String eventId,
    String paymentRequestId,
    Long reservationId,
    Long paymentId,
    Long userId,
    Long gameId,
    Long seatId,
    String reservationStatus,
    String paymentStatus,
    String deliveryMethod,
    String bookingChannel,
    String bookingAudienceType,
    String reason) {}
