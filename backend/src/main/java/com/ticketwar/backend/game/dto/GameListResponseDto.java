package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record GameListResponseDto(
        @Schema(description = "경기 목록")
        List<GameSummaryResponseDto> games
) {
}
