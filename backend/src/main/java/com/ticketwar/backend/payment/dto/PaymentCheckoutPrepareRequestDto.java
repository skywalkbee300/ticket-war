package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record PaymentCheckoutPrepareRequestDto(
    @NotNull @Positive @Schema(description = "경기 ID", example = "1") Long gameId,
    @NotEmpty @Schema(description = "결제 요청 ID 목록", example = "[\"pay_a\", \"pay_b\"]")
        List<@NotNull String> paymentRequestIds,
    @Schema(description = "사용자가 선택한 결제수단 타입", example = "CARD") String paymentMethodType,
    @Schema(description = "사용자가 선택한 결제수단 표시명", example = "신용/체크카드") String paymentMethodLabel) {

  public PaymentCheckoutPrepareRequestDto(Long gameId, List<String> paymentRequestIds) {
    this(gameId, paymentRequestIds, null, null);
  }
}
