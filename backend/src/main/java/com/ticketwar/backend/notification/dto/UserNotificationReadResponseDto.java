package com.ticketwar.backend.notification.dto;

import java.time.OffsetDateTime;

public record UserNotificationReadResponseDto(
    Long notificationId, boolean read, OffsetDateTime readAt) {}
