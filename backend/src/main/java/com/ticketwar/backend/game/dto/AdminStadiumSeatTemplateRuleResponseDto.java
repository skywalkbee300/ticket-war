package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminStadiumSeatTemplateRuleResponseDto(
    @Schema(description = "규칙 ID", example = "1") Long ruleId,
    @Schema(description = "구역", example = "1루") String section,
    @Schema(description = "시작 행 번호", example = "1") Integer rowStart,
    @Schema(description = "종료 행 번호", example = "5") Integer rowEnd,
    @Schema(description = "시작 좌석 번호", example = "1") Integer seatStart,
    @Schema(description = "종료 좌석 번호", example = "20") Integer seatEnd,
    @Schema(description = "기본 좌석 등급", example = "R") String grade,
    @Schema(description = "기본 가격", example = "120000") Integer price,
    @Schema(description = "생성 좌석 수", example = "100") Integer seatCount) {}
