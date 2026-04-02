package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PaymentEntryRequestDto(
        @NotNull
        @Schema(description = "경기 ID", example = "1")
        Long gameId,

        @NotNull
        @Schema(description = "좌석 ID", example = "101")
        Long seatId,

        @NotNull
        @Min(0)
        @Schema(description = "결제 금액", example = "120000")
        Integer amount,

        @NotBlank
        @Schema(description = "멱등 키", example = "checkout-user1-seat101-20260402")
        String idempotencyKey
) {
}
