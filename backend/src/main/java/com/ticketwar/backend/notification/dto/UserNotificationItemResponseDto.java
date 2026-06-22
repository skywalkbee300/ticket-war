package com.ticketwar.backend.notification.dto;

import java.time.OffsetDateTime;

public record UserNotificationItemResponseDto(
    Long notificationId,
    String type,
    String title,
    String body,
    String targetType,
    String targetId,
    boolean read,
    OffsetDateTime readAt,
    OffsetDateTime createdAt) {}
