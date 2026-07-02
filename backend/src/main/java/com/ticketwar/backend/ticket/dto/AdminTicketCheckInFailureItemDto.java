package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminTicketCheckInFailureItemDto(
    @Schema(description = "이력 ID", example = "1") Long eventId,
    @Schema(description = "티켓 번호", example = "tk_xxx") String ticketNumber,
    @Schema(description = "게이트", example = "GATE-A") String gate,
    @Schema(description = "검표 담당자 ID", example = "10") Long adminId,
    @Schema(description = "실패 코드", example = "TICKET_ALREADY_CHECKED_IN") String failureCode,
    @Schema(description = "실패 메시지", example = "이미 검표된 티켓입니다.") String message,
    @Schema(description = "검표 시각", example = "2026-07-02T18:00:00+09:00")
        OffsetDateTime checkedAt) {}
