package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public record AdminGameUpsertRequestDto(
    @NotBlank @Size(max = 100) @Schema(description = "홈팀 이름", example = "두산 베어스") String homeTeam,
    @NotBlank @Size(max = 100) @Schema(description = "원정팀 이름", example = "LG 트윈스") String awayTeam,
    @NotNull @Schema(description = "경기 시작 시각", example = "2026-05-01T18:30:00+09:00")
        OffsetDateTime startsAt,
    @NotBlank @Size(max = 120) @Schema(description = "경기장 이름", example = "잠실 야구장")
        String stadiumName) {}
