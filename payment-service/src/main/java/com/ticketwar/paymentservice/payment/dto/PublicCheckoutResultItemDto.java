package com.ticketwar.paymentservice.payment.dto;

public record PublicCheckoutResultItemDto(
    String paymentRequestId,
    Long seatId,
    String paymentStatus,
    String reservationStatus,
    String seatStatus,
    boolean reservationStatePending,
    boolean applied,
    String ignoredReason) {}
