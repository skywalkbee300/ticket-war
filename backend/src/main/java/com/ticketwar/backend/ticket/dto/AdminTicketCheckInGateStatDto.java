package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminTicketCheckInGateStatDto(
    @Schema(description = "게이트", example = "GATE-A") String gate,
    @Schema(description = "총 검표 시도", example = "120") long totalCount,
    @Schema(description = "성공 수", example = "110") long successCount,
    @Schema(description = "실패 수", example = "8") long failureCount,
    @Schema(description = "중복 검표 수", example = "2") long duplicateCount) {}
