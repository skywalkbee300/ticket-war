package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PublicRefundablePaymentItemResponseDto(
    String paymentRequestId,
    Long gameId,
    Long seatId,
    OffsetDateTime refundableUntil,
    OffsetDateTime respondedAt) {}
