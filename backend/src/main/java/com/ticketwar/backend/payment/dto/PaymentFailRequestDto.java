package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PaymentFailRequestDto(
        @Schema(description = "실패 사유", example = "사용자 결제 취소")
        String reason
) {
}
