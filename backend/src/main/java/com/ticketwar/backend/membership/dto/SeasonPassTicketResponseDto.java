package com.ticketwar.backend.membership.dto;

import java.time.OffsetDateTime;

public record SeasonPassTicketResponseDto(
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
    boolean used,
    boolean transferable,
    String policyGuide) {}
