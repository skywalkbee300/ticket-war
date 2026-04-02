package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SeatResponseDto(
        @Schema(description = "좌석 ID", example = "101")
        Long seatId,
        @Schema(description = "구역", example = "1루")
        String section,
        @Schema(description = "열", example = "A")
        String rowLabel,
        @Schema(description = "번호", example = "5")
        Integer seatNumber,
        @Schema(description = "등급", example = "R")
        String grade,
        @Schema(description = "가격", example = "120000")
        Integer price,
        @Schema(description = "상태", example = "AVAILABLE")
        String status
) {
}
