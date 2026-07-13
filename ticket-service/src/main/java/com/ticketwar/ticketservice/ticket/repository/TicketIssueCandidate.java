package com.ticketwar.ticketservice.ticket.repository;

import java.time.OffsetDateTime;

public record TicketIssueCandidate(
    Long reservationId,
    Long paymentId,
    String paymentRequestId,
    Long userId,
    Long gameId,
    Long seatId,
    String deliveryMethod,
    String bookingChannel,
    String bookingAudienceType,
    String stadiumName,
    String homeTeam,
    String awayTeam,
    OffsetDateTime startsAt,
    String gameStatus,
    String gameStatusReason,
    String section,
    String rowLabel,
    Integer seatNumber,
    String ticketType,
    Integer priceSnapshot,
    Integer basePriceSnapshot,
    Integer discountAmountSnapshot,
    String promotionCode,
    Integer promotionDiscountAmount,
    Integer paymentAmount) {}
