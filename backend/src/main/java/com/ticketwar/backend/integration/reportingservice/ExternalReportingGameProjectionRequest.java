package com.ticketwar.backend.integration.reportingservice;

import java.time.OffsetDateTime;

public record ExternalReportingGameProjectionRequest(
    Long gameId,
    String homeTeam,
    String awayTeam,
    String stadiumName,
    OffsetDateTime startsAt,
    String status,
    Long openMinutesBeforeGame,
    Long closeMinutesBeforeGame,
    OffsetDateTime updatedAt) {}
