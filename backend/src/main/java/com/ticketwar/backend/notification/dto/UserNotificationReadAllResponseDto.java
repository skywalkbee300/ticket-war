package com.ticketwar.backend.notification.dto;

import java.time.OffsetDateTime;

public record UserNotificationReadAllResponseDto(int updatedCount, OffsetDateTime readAt) {}
