package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record ReservationSnapshotUpsertRequestDto(
    @NotNull Long reservationId,
    @NotNull Long userId,
    @NotNull Long gameId,
    @NotNull Long seatId,
    @NotBlank String status,
    @NotBlank String seatStatus,
    OffsetDateTime holdExpiresAt,
    OffsetDateTime confirmedAt,
    OffsetDateTime cancelledAt,
    String failureReason,
    String bookingChannel,
    String bookingAudienceType,
    Integer priceSnapshot,
    String ticketType,
    String deliveryMethod) {}
