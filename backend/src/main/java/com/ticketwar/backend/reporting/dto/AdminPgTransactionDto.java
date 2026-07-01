package com.ticketwar.backend.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.OffsetDateTime;

public record AdminPgTransactionDto(
    @NotBlank String paymentRequestId,
    String providerTransactionId,
    @NotBlank String status,
    @NotNull @PositiveOrZero Integer amount,
    OffsetDateTime occurredAt) {}
