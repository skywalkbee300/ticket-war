package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import java.time.OffsetDateTime;

public record ReservationUpdateCommand(
    ReservationStatus status,
    String seatStatus,
    OffsetDateTime holdExpiresAt,
    OffsetDateTime confirmedAt,
    OffsetDateTime cancelledAt,
    String failureReason,
    OffsetDateTime updatedAt) {}
