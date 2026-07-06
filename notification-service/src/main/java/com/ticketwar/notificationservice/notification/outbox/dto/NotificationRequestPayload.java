package com.ticketwar.notificationservice.notification.outbox.dto;

import com.ticketwar.notificationservice.notification.entity.NotificationType;

public record NotificationRequestPayload(
    Long userId,
    NotificationType type,
    String title,
    String body,
    String targetType,
    String targetId,
    String dedupeKey) {}
