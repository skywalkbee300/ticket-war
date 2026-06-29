package com.ticketwar.backend.resale.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ResaleWaitlistRegisterRequestDto(
    @NotNull @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID. null이면 경기 단위 대기", example = "101") Long seatId) {}
