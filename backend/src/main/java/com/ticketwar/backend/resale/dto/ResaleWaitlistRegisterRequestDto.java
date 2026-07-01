package com.ticketwar.backend.resale.dto;

import com.ticketwar.backend.game.entity.SeatGrade;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ResaleWaitlistRegisterRequestDto(
    @NotNull @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID. null이면 경기/구역/등급 단위 대기", example = "101") Long seatId,
    @Schema(description = "희망 구역. seatId가 있으면 무시", example = "1루") String preferredSection,
    @Schema(description = "희망 등급. seatId가 있으면 무시", example = "R") SeatGrade preferredGrade) {}
