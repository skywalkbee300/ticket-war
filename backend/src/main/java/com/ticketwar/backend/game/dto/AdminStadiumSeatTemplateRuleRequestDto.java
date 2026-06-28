package com.ticketwar.backend.game.dto;

import com.ticketwar.backend.game.entity.SeatGrade;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AdminStadiumSeatTemplateRuleRequestDto(
    @NotBlank @Schema(description = "구역", example = "1루") String section,
    @NotNull @Min(1) @Schema(description = "시작 행 번호", example = "1") Integer rowStart,
    @NotNull @Min(1) @Schema(description = "종료 행 번호", example = "5") Integer rowEnd,
    @NotNull @Min(1) @Schema(description = "시작 좌석 번호", example = "1") Integer seatStart,
    @NotNull @Min(1) @Schema(description = "종료 좌석 번호", example = "20") Integer seatEnd,
    @NotNull @Schema(description = "기본 좌석 등급", example = "R") SeatGrade grade,
    @NotNull @Min(1) @Schema(description = "기본 가격", example = "120000") Integer price) {}
