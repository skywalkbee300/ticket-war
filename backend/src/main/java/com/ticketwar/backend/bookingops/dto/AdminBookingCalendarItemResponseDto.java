package com.ticketwar.backend.bookingops.dto;

import java.time.OffsetDateTime;

public record AdminBookingCalendarItemResponseDto(
    Long gameId,
    String homeTeam,
    String awayTeam,
    String stadiumName,
    OffsetDateTime gameStartsAt,
    String gameStatus,
    String statusReason,
    OffsetDateTime earlyPresaleOpenAt,
    OffsetDateTime presaleOpenAt,
    OffsetDateTime generalOpenAt,
    OffsetDateTime closeAt,
    String openStatus) {}
