package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record PublicCheckoutPrepareRequestDto(
    @NotNull @Positive Long gameId,
    @NotEmpty List<@NotNull String> paymentRequestIds,
    String paymentMethodType,
    String paymentMethodLabel) {}
