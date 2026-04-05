package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record PaymentWebhookResponseDto(
    @Schema(description = "웹훅 이벤트 ID", example = "evt_20260405_001") String eventId,
    @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,
    @Schema(description = "이벤트 타입", example = "PAYMENT_SUCCEEDED") String eventType,
    @Schema(description = "상태 반영 여부", example = "true") boolean applied,
    @Schema(description = "중복 이벤트 여부", example = "false") boolean duplicate,
    @Schema(description = "미반영 사유", example = "ALREADY_SUCCESS") String ignoredReason,
    @Schema(description = "결제 상태", example = "SUCCESS") String paymentStatus,
    @Schema(description = "예약 상태", example = "CONFIRMED") String reservationStatus,
    @Schema(description = "좌석 상태", example = "BOOKED") String seatStatus,
    @Schema(description = "결제 응답 처리 시각") OffsetDateTime respondedAt) {}
