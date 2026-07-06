package com.ticketwar.ticketservice.ticket.repository;

import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import java.time.OffsetDateTime;

public record TicketUpdateCommand(
    TicketStatus status,
    OffsetDateTime checkedInAt,
    String checkedInGate,
    Long checkedInByAdminId,
    OffsetDateTime cancelledAt,
    OffsetDateTime updatedAt) {}
