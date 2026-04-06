package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record HoldSeatBatchResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 Hold 결과 목록") List<HoldSeatResponseDto> holds) {}
