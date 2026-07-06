package com.ticketwar.backend.integration.paymentservice;

public record ExternalPaymentOperationRequest(
    String eventId, String reason, ExternalPaymentProviderMetadataRequest providerMetadata) {}
