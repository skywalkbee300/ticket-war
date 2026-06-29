package com.ticketwar.backend.groupbooking.dto;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

public record GroupBookingResponseDto(
    Long requestId,
    Long userId,
    Long gameId,
    String homeTeam,
    String awayTeam,
    OffsetDateTime startsAt,
    String stadiumName,
    Integer requestedSeatCount,
    String preferredSection,
    String preferredGrade,
    Integer budgetPerSeat,
    String contactName,
    String contactPhone,
    String memo,
    String status,
    List<Long> assignedReservationIds,
    OffsetDateTime assignedAt,
    Long assignedByAdminId,
    OffsetDateTime expiresAt,
    OffsetDateTime rejectedAt,
    String rejectionReason,
    OffsetDateTime canceledAt,
    String cancelReason,
    LocalDateTime createdAt) {}
