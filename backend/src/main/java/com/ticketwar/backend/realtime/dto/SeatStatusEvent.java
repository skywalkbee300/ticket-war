package com.ticketwar.backend.realtime.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SeatStatusEvent(
        SeatEventType eventType,
        String eventId,
        Long gameId,
        Long seatId,
        String seatStatus,
        String reservationStatus,
        String paymentStatus,
        Long actorUserId,
        OffsetDateTime holdExpiresAt,
        OffsetDateTime occurredAt
) {
    public SeatStatusEvent {
        if (eventId == null || eventId.isBlank()) {
            eventId = UUID.randomUUID().toString();
        }
        if (occurredAt == null) {
            occurredAt = OffsetDateTime.now();
        }
    }
}
