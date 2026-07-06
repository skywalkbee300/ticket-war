package com.ticketwar.backend.integration.paymentservice;

import java.time.OffsetDateTime;

public record ExternalPaymentOperationResponse(
    String paymentRequestId,
    Long reservationId,
    String status,
    boolean applied,
    boolean duplicate,
    String ignoredReason,
    OffsetDateTime respondedAt) {}
