package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record HoldSeatRequestDto(
        @NotNull
        @Schema(description = "경기 ID", example = "1")
        Long gameId,

        @NotNull
        @Schema(description = "좌석 ID", example = "101")
        Long seatId
) {
}
