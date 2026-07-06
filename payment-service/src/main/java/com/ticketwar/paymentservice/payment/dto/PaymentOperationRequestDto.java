package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

public record PaymentOperationRequestDto(
    @Size(max = 120) String eventId,
    @Size(max = 500) String reason,
    @Valid PaymentProviderMetadataDto providerMetadata) {}
