package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record PaymentWebhookRequestDto(
    @NotBlank @Schema(description = "웹훅 이벤트 ID", example = "evt_20260405_001") String eventId,
    @NotBlank @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,
    @NotBlank @Schema(description = "이벤트 타입", example = "PAYMENT_SUCCEEDED") String eventType,
    @Schema(description = "실패 사유(실패 이벤트일 때만 사용)", example = "PG timeout") String reason) {}
