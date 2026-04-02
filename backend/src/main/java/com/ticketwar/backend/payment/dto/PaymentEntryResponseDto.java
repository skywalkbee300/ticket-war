package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

public record PaymentEntryResponseDto(
        @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,

        @Schema(description = "예약 ID", example = "1001")
        Long reservationId,

        @Schema(description = "좌석 ID", example = "101")
        Long seatId,

        @Schema(description = "결제 상태", example = "READY")
        String paymentStatus,

        @Schema(description = "예약 상태", example = "PAYMENT_PENDING")
        String reservationStatus,

        @Schema(description = "좌석 상태", example = "HELD")
        String seatStatus,

        @Schema(description = "Hold 만료 시각", example = "2026-04-02T10:30:00+09:00")
        OffsetDateTime holdExpiresAt
) {
}
