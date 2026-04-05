package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record PaymentCheckoutCompleteRequestDto(
    @NotBlank @Schema(description = "결제창 세션 토큰") String checkoutToken,
    @NotBlank @Schema(description = "결제창 결과", example = "SUCCESS") String outcome,
    @Schema(description = "실패/취소 사유", example = "사용자 결제 취소") String reason) {}
