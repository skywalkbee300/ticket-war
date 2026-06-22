package com.ticketwar.backend.game.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public record AdminGamePostponeRequestDto(
    @NotNull @Schema(description = "변경 경기 시작 시각", example = "2026-05-02T18:30:00+09:00")
        OffsetDateTime startsAt,
    @NotBlank @Size(max = 500) @Schema(description = "연기 사유", example = "우천 연기") String reason) {}
