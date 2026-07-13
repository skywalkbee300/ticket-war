package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.domain.SeatStatus;
import java.time.OffsetDateTime;

public record SeatCatalogRecord(
    Long seatId,
    Long gameId,
    SeatStatus status,
    Integer price,
    OffsetDateTime bookingOpenAt,
    OffsetDateTime bookingCloseAt) {}
