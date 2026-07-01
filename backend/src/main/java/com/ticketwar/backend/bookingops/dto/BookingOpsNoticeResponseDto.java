package com.ticketwar.backend.bookingops.dto;

import java.time.OffsetDateTime;

public record BookingOpsNoticeResponseDto(
    Long noticeId,
    String title,
    String message,
    String targetScreen,
    int priority,
    OffsetDateTime startsAt,
    OffsetDateTime endsAt,
    boolean active,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {}
