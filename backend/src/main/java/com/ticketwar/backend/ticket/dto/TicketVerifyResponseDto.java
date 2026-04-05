package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record TicketVerifyResponseDto(
    @Schema(description = "티켓 번호", example = "tk_0d1f74572f4f4d5ba6ea0ec63a6f8f31")
        String ticketNumber,
    @Schema(description = "검표 성공 여부", example = "true") boolean verified,
    @Schema(description = "티켓 상태", example = "CHECKED_IN") String status,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "게이트", example = "GATE-A") String gate,
    @Schema(description = "검표 시각", example = "2026-05-10T18:28:00+09:00")
        OffsetDateTime checkedInAt) {}
