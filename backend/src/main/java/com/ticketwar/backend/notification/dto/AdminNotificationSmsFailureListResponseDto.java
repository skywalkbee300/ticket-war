package com.ticketwar.backend.notification.dto;

import java.util.List;

public record AdminNotificationSmsFailureListResponseDto(
    List<AdminNotificationSmsFailureItemResponseDto> notifications) {}
