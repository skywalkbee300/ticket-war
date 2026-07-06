package com.ticketwar.backend.integration.paymentservice;

import java.time.OffsetDateTime;

public record ExternalPaymentWebhookResponse(
    String eventId,
    String paymentRequestId,
    String eventType,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    String paymentStatus,
    OffsetDateTime respondedAt) {}
