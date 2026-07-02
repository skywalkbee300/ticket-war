package com.ticketwar.backend.reporting.dto;

import java.time.OffsetDateTime;

public record AdminOpsDashboardOpenStatusDto(
    Long gameId,
    String gameLabel,
    String stadiumName,
    OffsetDateTime startsAt,
    String gameStatus,
    String openStatus) {}
