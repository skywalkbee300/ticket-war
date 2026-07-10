package com.ticketwar.ticketservice.ticket.dto;

public record TicketIssueRequestDto(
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
