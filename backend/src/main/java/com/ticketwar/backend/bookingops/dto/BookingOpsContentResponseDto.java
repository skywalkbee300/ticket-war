package com.ticketwar.backend.bookingops.dto;

import java.time.OffsetDateTime;

public record BookingOpsContentResponseDto(
    Long contentId,
    String contentType,
    String contentKey,
    String title,
    String body,
    String imageUrl,
    String targetScreen,
    int priority,
    boolean active,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {}
