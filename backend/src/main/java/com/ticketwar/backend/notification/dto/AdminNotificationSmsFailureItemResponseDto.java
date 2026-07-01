package com.ticketwar.backend.notification.dto;

import java.time.OffsetDateTime;

public record AdminNotificationSmsFailureItemResponseDto(
    Long notificationId,
    Long userId,
    String type,
    String title,
    String targetType,
    String targetId,
    String smsStatus,
    Integer smsRetryCount,
    OffsetDateTime smsNextAttemptAt,
    OffsetDateTime smsLastAttemptAt,
    String smsFailureMessage,
    OffsetDateTime createdAt) {}
