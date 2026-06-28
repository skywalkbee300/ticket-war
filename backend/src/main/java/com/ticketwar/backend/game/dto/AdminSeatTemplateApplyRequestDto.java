package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record AdminSeatTemplateApplyRequestDto(
    @NotNull @Schema(description = "좌석 템플릿 ID", example = "1") Long templateId) {}
