package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record PaymentBatchActionRequestDto(
    @NotEmpty @Schema(description = "결제 요청 ID 목록") List<@NotBlank String> paymentRequestIds,
    @Schema(description = "실패 사유(실패 배치에서만 사용)", example = "사용자 결제 취소") String reason) {}
