package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PaymentCheckoutCompleteRequestDto(
    @Schema(description = "결제창 세션 토큰") String checkoutToken,
    @Schema(description = "결제창 결과(선택)", example = "SUCCESS") String outcome,
    @Schema(description = "PG 공급자 코드(선택)", example = "TICKET_WAR_SANDBOX") String provider,
    @Schema(description = "PG 상태 코드(선택)", example = "PAID") String providerStatus,
    @Schema(description = "PG 거래 ID(선택)", example = "tx_20260406120000123")
        String providerTransactionId,
    @Schema(description = "실패/취소 사유", example = "사용자 결제 취소") String reason) {}
