package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record SeatResponseDto(
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "구역", example = "1루") String section,
    @Schema(description = "열", example = "A") String rowLabel,
    @Schema(description = "번호", example = "5") Integer seatNumber,
    @Schema(description = "등급", example = "R") String grade,
    @Schema(description = "적용 가격", example = "108000") Integer price,
    @Schema(description = "기준 가격", example = "120000") Integer basePrice,
    @Schema(description = "할인 금액", example = "12000") Integer discountAmount,
    @Schema(description = "권종", example = "ADULT") String ticketType,
    @Schema(description = "적용 가격 정책명", example = "주말 R석 10% 할인", nullable = true)
        String pricingPolicyName,
    @Schema(description = "상태", example = "AVAILABLE") String status,
    @Schema(description = "현재 로그인 사용자의 Hold 좌석 여부", example = "false") boolean heldByMe,
    @Schema(description = "활성 Hold 예약 ID", example = "1001", nullable = true)
        Long holdReservationId,
    @Schema(description = "활성 Hold 만료 시각", example = "2026-04-02T10:30:00+09:00", nullable = true)
        OffsetDateTime holdExpiresAt) {}
