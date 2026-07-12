package com.ticketwar.reportingservice.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.OffsetDateTime;

public record ReportingGameProjectionRequestDto(
    @NotNull Long gameId,
    @NotBlank String homeTeam,
    @NotBlank String awayTeam,
    @NotBlank String stadiumName,
    @NotNull OffsetDateTime startsAt,
    @NotBlank @Pattern(regexp = "SCHEDULED|OPEN|CLOSED|CANCELED|POSTPONED") String status,
    Long openMinutesBeforeGame,
    Long closeMinutesBeforeGame,
    @NotNull OffsetDateTime updatedAt) {}
