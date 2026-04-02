package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

public record HoldSeatResponseDto(
        @Schema(description = "예약 ID", example = "1001")
        Long reservationId,

        @Schema(description = "경기 ID", example = "1")
        Long gameId,

        @Schema(description = "좌석 ID", example = "101")
        Long seatId,

        @Schema(description = "좌석 상태", example = "HELD")
        String seatStatus,

        @Schema(description = "Hold 만료 시각", example = "2026-04-02T10:30:00+09:00")
        OffsetDateTime holdExpiresAt
) {
}
