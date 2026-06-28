package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminSeatTemplateGenerateResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "템플릿 ID", example = "1") Long templateId,
    @Schema(description = "생성 좌석 수", example = "300") Integer createdCount,
    @Schema(description = "최종 좌석 목록") List<AdminSeatResponseDto> seats) {}
