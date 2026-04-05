package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record AdminPaymentBatchCancelRequestDto(
    @NotEmpty @Schema(description = "결제 요청 ID 목록") List<@NotBlank String> paymentRequestIds,
    @NotBlank @Schema(description = "운영자 취소/환불 보상 사유", example = "웹훅 장애로 인한 수동 보상")
        String reason) {}
