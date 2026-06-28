package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record AdminStadiumSeatTemplateUpsertRequestDto(
    @NotBlank @Schema(description = "템플릿 이름", example = "잠실 기본 좌석") String name,
    @NotBlank @Schema(description = "경기장 이름", example = "잠실 야구장") String stadiumName,
    @Schema(description = "설명", example = "MVP용 간소화 좌석 템플릿") String description,
    @Schema(description = "활성 여부", example = "true") Boolean active,
    @NotEmpty @Schema(description = "구역/행/좌석 생성 규칙")
        List<@Valid AdminStadiumSeatTemplateRuleRequestDto> rules) {}
