package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record GameSummaryResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "홈팀", example = "두산 베어스") String homeTeam,
    @Schema(description = "원정팀", example = "LG 트윈스") String awayTeam,
    @Schema(description = "경기 시작 시각", example = "2026-04-10T18:30:00+09:00")
        OffsetDateTime startsAt,
    @Schema(description = "경기장 이름", example = "잠실 야구장") String stadiumName,
    @Schema(description = "경기 상태", example = "SCHEDULED") String status,
    @Schema(description = "경기 상태 사유", example = "우천 연기") String statusReason,
    OffsetDateTime generalOpenAt,
    OffsetDateTime presaleOpenAt,
    OffsetDateTime bookingCloseAt) {
  public GameSummaryResponseDto(
      Long gameId,
      String homeTeam,
      String awayTeam,
      OffsetDateTime startsAt,
      String stadiumName,
      String status,
      String statusReason) {
    this(gameId, homeTeam, awayTeam, startsAt, stadiumName, status, statusReason, null, null, null);
  }
}
