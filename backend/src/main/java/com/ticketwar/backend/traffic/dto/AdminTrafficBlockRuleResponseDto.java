package com.ticketwar.backend.traffic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminTrafficBlockRuleResponseDto(
    @Schema(description = "차단 ID", example = "1") Long blockId,
    @Schema(description = "차단 대상 유형", example = "IP") String targetType,
    @Schema(description = "차단 대상 값", example = "203.0.113.10") String targetValue,
    @Schema(description = "차단 사유", example = "짧은 시간 과도한 대기열 재진입") String reason,
    @Schema(description = "리스크 점수", example = "120") int riskScore,
    @Schema(description = "활성 여부", example = "true") boolean active,
    @Schema(description = "차단 만료 시각", example = "2026-07-02T18:10:00+09:00")
        OffsetDateTime expiresAt,
    @Schema(description = "생성 관리자 ID", example = "1") Long createdBy,
    @Schema(description = "생성 시각", example = "2026-07-02T18:00:00+09:00")
        OffsetDateTime createdAt,
    @Schema(description = "해제 관리자 ID", example = "2") Long releasedBy,
    @Schema(description = "해제 시각", example = "2026-07-02T18:05:00+09:00")
        OffsetDateTime releasedAt,
    @Schema(description = "해제 사유", example = "오탐 해제") String releaseReason) {}
