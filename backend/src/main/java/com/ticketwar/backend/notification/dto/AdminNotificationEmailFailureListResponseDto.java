package com.ticketwar.backend.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminNotificationEmailFailureListResponseDto(
    @Schema(description = "실패/재시도 대상 이메일 알림 목록")
        List<AdminNotificationEmailFailureItemResponseDto> notifications) {}
