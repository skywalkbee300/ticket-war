package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PublicPaymentResultResponseDto(
    String paymentRequestId,
    String paymentStatus,
    String reservationStatus,
    String seatStatus,
    OffsetDateTime respondedAt) {}
