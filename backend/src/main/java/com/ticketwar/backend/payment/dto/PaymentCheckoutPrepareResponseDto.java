package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record PaymentCheckoutPrepareResponseDto(
    @Schema(description = "결제창 세션 토큰") String checkoutToken,
    @Schema(description = "세션 만료 시각") OffsetDateTime expiresAt) {}
