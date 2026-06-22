package com.ticketwar.backend.notification.dto;

import java.util.List;

public record UserNotificationListResponseDto(
    List<UserNotificationItemResponseDto> notifications) {}
