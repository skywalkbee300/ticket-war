package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record PaymentCheckoutPrepareResponseDto(
    @Schema(description = "결제창 세션 토큰") String checkoutToken,
    @Schema(description = "세션 만료 시각") OffsetDateTime expiresAt,
    @Schema(description = "PG 공급자 코드", example = "TICKET_WAR_SANDBOX") String provider,
    @Schema(description = "PG 샌드박스 결제창 URL") String checkoutUrl,
    @Schema(description = "결제 완료 후 콜백 URL") String callbackUrl,
    @Schema(description = "대상 결제 요청 건수", example = "2") int paymentRequestCount,
    @Schema(description = "총 결제 금액(원)", example = "240000") int totalAmount) {}
