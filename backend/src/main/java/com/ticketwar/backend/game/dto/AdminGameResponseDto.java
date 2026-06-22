package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminGameResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "홈팀 이름", example = "두산 베어스") String homeTeam,
    @Schema(description = "원정팀 이름", example = "LG 트윈스") String awayTeam,
    @Schema(description = "경기 시작 시각", example = "2026-05-01T18:30:00+09:00")
        OffsetDateTime startsAt,
    @Schema(description = "경기장 이름", example = "잠실 야구장") String stadiumName,
    @Schema(description = "경기 상태", example = "SCHEDULED") String status,
    @Schema(description = "경기 상태 사유", example = "우천 취소") String statusReason) {

  public AdminGameResponseDto(
      Long gameId, String homeTeam, String awayTeam, OffsetDateTime startsAt, String stadiumName) {
    this(gameId, homeTeam, awayTeam, startsAt, stadiumName, "SCHEDULED", null);
  }
}
