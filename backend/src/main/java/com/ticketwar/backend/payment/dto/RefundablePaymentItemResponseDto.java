package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record RefundablePaymentItemResponseDto(
    @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "환불 가능 마감 시각", example = "2026-06-10T17:30:00+09:00")
        OffsetDateTime refundableUntil,
    @Schema(description = "결제 성공 반영 시각", example = "2026-06-10T16:15:00+09:00")
        OffsetDateTime respondedAt) {}
