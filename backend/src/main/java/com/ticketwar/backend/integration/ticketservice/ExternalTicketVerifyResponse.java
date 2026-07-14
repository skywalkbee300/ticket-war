package com.ticketwar.backend.integration.ticketservice;

import java.time.OffsetDateTime;

public record ExternalTicketVerifyResponse(
    String ticketNumber,
    boolean verified,
    String status,
    Long gameId,
    Long seatId,
    String gate,
    OffsetDateTime checkedInAt,
    String errorCode) {}
