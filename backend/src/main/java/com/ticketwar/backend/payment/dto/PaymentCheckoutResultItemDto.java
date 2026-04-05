package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PaymentCheckoutResultItemDto(
    @Schema(description = "결제 요청 ID") String paymentRequestId,
    @Schema(description = "좌석 ID", nullable = true) Long seatId,
    @Schema(description = "결제 상태", nullable = true) String paymentStatus,
    @Schema(description = "예약 상태", nullable = true) String reservationStatus,
    @Schema(description = "좌석 상태", nullable = true) String seatStatus,
    @Schema(description = "이벤트 반영 여부") boolean applied,
    @Schema(description = "미반영 사유 코드", nullable = true) String ignoredReason) {}
