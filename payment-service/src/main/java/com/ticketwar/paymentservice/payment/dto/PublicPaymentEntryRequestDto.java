package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record PublicPaymentEntryRequestDto(
    @NotNull Long gameId,
    @NotNull Long seatId,
    @NotNull @PositiveOrZero Integer amount,
    @NotBlank String idempotencyKey,
    String ticketType,
    String promotionCode,
    String deliveryMethod) {}
