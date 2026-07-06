package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PaymentWebhookResponseDto(
    String eventId,
    String paymentRequestId,
    String eventType,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    String paymentStatus,
    OffsetDateTime respondedAt) {}
