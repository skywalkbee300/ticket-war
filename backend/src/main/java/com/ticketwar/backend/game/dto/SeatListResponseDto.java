package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record SeatListResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "취소/환불 마감 기준(경기 시작 N분 전)", example = "30")
        Long cancellationDeadlineMinutesBeforeGame,
    @Schema(description = "경기 상태", example = "SCHEDULED") String gameStatus,
    @Schema(description = "경기 상태 사유", example = "우천 취소") String gameStatusReason,
    @Schema(description = "좌석 목록") List<SeatResponseDto> seats) {}
