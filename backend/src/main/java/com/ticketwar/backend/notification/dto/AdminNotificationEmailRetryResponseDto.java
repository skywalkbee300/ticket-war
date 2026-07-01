package com.ticketwar.backend.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminNotificationEmailRetryResponseDto(
    @Schema(description = "재시도 요청 처리 여부", example = "true") boolean retried) {}
