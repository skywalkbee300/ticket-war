package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record SeatListResponseDto(
        @Schema(description = "경기 ID", example = "1")
        Long gameId,
        @Schema(description = "좌석 목록")
        List<SeatResponseDto> seats
) {
}
