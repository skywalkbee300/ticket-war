package com.ticketwar.backend.game.dto;

import com.ticketwar.backend.game.entity.SeatGrade;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AdminSeatGradePriceUpdateRequestDto(
    @NotNull @Schema(description = "변경 대상 좌석 등급", example = "R") SeatGrade grade,
    @NotNull @Min(1) @Schema(description = "적용할 가격", example = "110000") Integer price) {}
