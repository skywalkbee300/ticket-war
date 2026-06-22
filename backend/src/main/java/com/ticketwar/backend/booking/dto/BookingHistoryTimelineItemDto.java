package com.ticketwar.backend.booking.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record BookingHistoryTimelineItemDto(
    @Schema(description = "타임라인 이벤트 유형", example = "PAYMENT_SUCCESS") String type,
    @Schema(description = "사용자 노출 문구", example = "결제가 완료되었습니다.") String label,
    @Schema(description = "이벤트 발생 시각", example = "2026-05-10T18:20:00+09:00") String occurredAt) {}
