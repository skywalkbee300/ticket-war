package com.ticketwar.backend.integration.payment;

import java.time.OffsetDateTime;

public record PaymentReservationTransitionResult(
    Long gameId,
    Long reservationId,
    Long seatId,
    String seatStatus,
    String reservationStatus,
    Long userId,
    OffsetDateTime holdExpiresAt) {}
