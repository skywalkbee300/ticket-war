package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

public record AdminTicketCheckInStatsResponseDto(
    @Schema(description = "조회 시작 시각", example = "2026-07-02T00:00:00+09:00")
        OffsetDateTime from,
    @Schema(description = "조회 종료 시각", example = "2026-07-02T23:59:59+09:00")
        OffsetDateTime to,
    @Schema(description = "총 검표 시도", example = "120") long totalCount,
    @Schema(description = "성공 수", example = "110") long successCount,
    @Schema(description = "실패 수", example = "8") long failureCount,
    @Schema(description = "중복 검표 수", example = "2") long duplicateCount,
    @Schema(description = "게이트별 통계") List<AdminTicketCheckInGateStatDto> gateStats,
    @Schema(description = "담당자별 통계") List<AdminTicketCheckInAdminStatDto> adminStats,
    @Schema(description = "최근 실패 이력") List<AdminTicketCheckInFailureItemDto> recentFailures) {}
