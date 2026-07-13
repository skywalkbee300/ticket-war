package com.ticketwar.paymentservice.payment.dto;

public record PublicCheckoutResultItemDto(
    String paymentRequestId,
    Long seatId,
    String paymentStatus,
    String reservationStatus,
    String seatStatus,
    boolean applied,
    String ignoredReason) {}
