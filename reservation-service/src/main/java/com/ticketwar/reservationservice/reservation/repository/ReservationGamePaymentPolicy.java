package com.ticketwar.reservationservice.reservation.repository;

import java.time.OffsetDateTime;

public record ReservationGamePaymentPolicy(
    Long gameId,
    OffsetDateTime startsAt,
    long cancellationDeadlineMinutesBeforeGame,
    boolean settlementClosed) {}
