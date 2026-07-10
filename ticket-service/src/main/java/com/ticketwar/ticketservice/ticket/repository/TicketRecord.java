package com.ticketwar.ticketservice.ticket.repository;

import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import java.time.OffsetDateTime;

public record TicketRecord(
    Long ticketId,
    Long reservationId,
    Long paymentId,
    String paymentRequestId,
    String ticketNumber,
    String qrNonce,
    TicketStatus status,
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
