package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminSeatTemplatePreviewResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "템플릿 ID", example = "1") Long templateId,
    @Schema(description = "템플릿 이름", example = "잠실 기본 좌석") String templateName,
    @Schema(description = "생성 예상 좌석 수", example = "300") Integer totalSeatCount,
    @Schema(description = "생성 차단 여부", example = "false") boolean blocked,
    @Schema(description = "생성 차단 사유", example = "이미 좌석이 존재합니다.") String blockedReason,
    @Schema(description = "구역별 생성 규칙") List<AdminStadiumSeatTemplateRuleResponseDto> rules) {}
