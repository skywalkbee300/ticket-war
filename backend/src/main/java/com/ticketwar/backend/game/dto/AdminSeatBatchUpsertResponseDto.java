package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminSeatBatchUpsertResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "신규 등록 좌석 수", example = "10") int createdCount,
    @Schema(description = "수정 좌석 수", example = "4") int updatedCount,
    @Schema(description = "최종 좌석 목록") List<AdminSeatResponseDto> seats) {}
