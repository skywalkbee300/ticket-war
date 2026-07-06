package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PaymentOperationResponseDto(
    String paymentRequestId,
    Long reservationId,
    String status,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    OffsetDateTime respondedAt) {}
