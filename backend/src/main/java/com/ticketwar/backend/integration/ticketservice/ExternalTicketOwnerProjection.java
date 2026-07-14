package com.ticketwar.backend.integration.ticketservice;

import java.time.OffsetDateTime;

public record ExternalTicketOwnerProjection(
    String ticketNumber,
    Long gameId,
    String stadiumName,
    String homeTeam,
    String awayTeam,
    OffsetDateTime startsAt,
    String gameStatus,
    Long seatId,
    String section,
    String rowLabel,
    Integer seatNumber,
    String bookingChannel,
    String deliveryMethod,
    String status,
    OffsetDateTime checkedInAt) {}
