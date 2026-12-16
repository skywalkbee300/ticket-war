package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record PublicPaymentBatchEntryItemRequestDto(
    @NotNull Long seatId,
    @NotNull @PositiveOrZero Integer amount,
    @NotBlank String idempotencyKey,
    String ticketType,
    String promotionCode,
    String deliveryMethod,
    Long reservationId) {
  public PublicPaymentBatchEntryItemRequestDto(
      Long seatId,
      Integer amount,
      String idempotencyKey,
      String ticketType,
      String promotionCode,
      String deliveryMethod) {
    this(seatId, amount, idempotencyKey, ticketType, promotionCode, deliveryMethod, null);
  }
}
