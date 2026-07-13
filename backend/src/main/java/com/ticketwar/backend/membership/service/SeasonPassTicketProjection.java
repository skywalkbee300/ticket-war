package com.ticketwar.backend.membership.service;

import java.time.OffsetDateTime;

public record SeasonPassTicketProjection(
    String ticketNumber,
    Long gameId,
    String homeTeam,
    String awayTeam,
    String stadiumName,
    OffsetDateTime startsAt,
    String gameStatus,
    Long seatId,
    String section,
    String rowLabel,
    Integer seatNumber,
    String ticketStatus,
    boolean mobileQr) {}
