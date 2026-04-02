package com.ticketwar.backend.realtime.dto;

import java.time.OffsetDateTime;

public record SeatStatusEvent(
        SeatEventType eventType,
        Long gameId,
        Long seatId,
        String seatStatus,
        String reservationStatus,
        String paymentStatus,
        Long actorUserId,
        OffsetDateTime holdExpiresAt,
        OffsetDateTime occurredAt
) {
}
