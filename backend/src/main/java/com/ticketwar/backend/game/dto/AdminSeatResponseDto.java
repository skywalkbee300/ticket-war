package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminSeatResponseDto(
    @Schema(description = "좌석 ID", example = "1001") Long seatId,
    @Schema(description = "구역", example = "1루") String section,
    @Schema(description = "열", example = "A") String rowLabel,
    @Schema(description = "좌석 번호", example = "12") Integer seatNumber,
    @Schema(description = "좌석 등급", example = "R") String grade,
    @Schema(description = "좌석 가격", example = "120000") Integer price,
    @Schema(description = "좌석 상태", example = "AVAILABLE") String status) {}
