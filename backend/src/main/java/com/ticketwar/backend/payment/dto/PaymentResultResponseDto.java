package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

public record PaymentResultResponseDto(
        @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,

        @Schema(description = "결제 상태", example = "SUCCESS")
        String paymentStatus,

        @Schema(description = "예약 상태", example = "CONFIRMED")
        String reservationStatus,

        @Schema(description = "좌석 상태", example = "BOOKED")
        String seatStatus,

        @Schema(description = "응답 시각", example = "2026-04-02T10:28:00+09:00")
        OffsetDateTime respondedAt
) {
}
