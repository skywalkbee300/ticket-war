package com.ticketwar.backend.integration.paymentservice;

public record ExternalPaymentWebhookRequest(
    String eventId,
    String paymentRequestId,
    String eventType,
    String reason,
    ExternalPaymentProviderMetadataRequest providerMetadata) {}
