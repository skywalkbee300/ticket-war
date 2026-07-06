package com.ticketwar.ticketservice.ticket.dto;

import java.time.OffsetDateTime;

public record TicketSnapshotResponseDto(
    Long ticketId,
    Long reservationId,
    Long paymentId,
    String ticketNumber,
    String status,
    Long userId,
    Long ownerUserId,
    Long gameId,
    Long seatId,
    String deliveryMethod,
    String bookingChannel,
    String bookingAudienceType,
    OffsetDateTime issuedAt,
    OffsetDateTime checkedInAt,
    String checkedInGate,
    Long checkedInByAdminId,
    OffsetDateTime cancelledAt) {}
