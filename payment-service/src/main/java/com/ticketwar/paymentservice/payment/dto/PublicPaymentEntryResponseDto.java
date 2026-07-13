package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PublicPaymentEntryResponseDto(
    String paymentRequestId,
    Long reservationId,
    Long seatId,
    String paymentStatus,
    String reservationStatus,
    String seatStatus,
    OffsetDateTime holdExpiresAt) {}
