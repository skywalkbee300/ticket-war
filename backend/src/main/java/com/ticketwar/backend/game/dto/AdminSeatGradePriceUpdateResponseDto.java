package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminSeatGradePriceUpdateResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "적용한 좌석 등급", example = "R") String grade,
    @Schema(description = "적용된 가격", example = "110000") Integer price,
    @Schema(description = "수정된 좌석 수", example = "20") int updatedCount) {}
