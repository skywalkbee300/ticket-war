package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminTicketCheckInAdminStatDto(
    @Schema(description = "검표 담당자 ID", example = "10") Long adminId,
    @Schema(description = "총 검표 시도", example = "80") long totalCount,
    @Schema(description = "성공 수", example = "76") long successCount,
    @Schema(description = "실패 수", example = "4") long failureCount) {}
