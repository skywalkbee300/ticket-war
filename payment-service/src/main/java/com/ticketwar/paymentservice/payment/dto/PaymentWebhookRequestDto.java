package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentWebhookRequestDto(
    @NotBlank @Size(max = 120) String eventId,
    @NotBlank @Size(max = 120) String paymentRequestId,
    @NotBlank @Size(max = 80) String eventType,
    @Size(max = 500) String reason,
    @Valid PaymentProviderMetadataDto providerMetadata) {}
