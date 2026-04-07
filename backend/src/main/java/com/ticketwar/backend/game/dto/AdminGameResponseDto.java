package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminGameResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "홈팀 이름", example = "두산 베어스") String homeTeam,
    @Schema(description = "원정팀 이름", example = "LG 트윈스") String awayTeam,
    @Schema(description = "경기 시작 시각", example = "2026-05-01T18:30:00+09:00")
        OffsetDateTime startsAt,
    @Schema(description = "경기장 이름", example = "잠실 야구장") String stadiumName) {}
