package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AdminPaymentCancelRequestDto(
    @NotBlank @Schema(description = "운영자 취소/환불 보상 사유", example = "PG 성공 콜백 누락 보상 처리")
        String reason) {}
