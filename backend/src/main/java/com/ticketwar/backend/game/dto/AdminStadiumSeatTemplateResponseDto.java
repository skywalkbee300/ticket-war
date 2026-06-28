package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminStadiumSeatTemplateResponseDto(
    @Schema(description = "템플릿 ID", example = "1") Long templateId,
    @Schema(description = "템플릿 이름", example = "잠실 기본 좌석") String name,
    @Schema(description = "경기장 이름", example = "잠실 야구장") String stadiumName,
    @Schema(description = "설명", example = "MVP용 간소화 좌석 템플릿") String description,
    @Schema(description = "활성 여부", example = "true") boolean active,
    @Schema(description = "전체 생성 좌석 수", example = "300") Integer totalSeatCount,
    @Schema(description = "구역/행/좌석 생성 규칙") List<AdminStadiumSeatTemplateRuleResponseDto> rules) {}
