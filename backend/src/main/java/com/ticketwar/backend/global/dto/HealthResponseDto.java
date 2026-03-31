package com.ticketwar.backend.global.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record HealthResponseDto(
        @Schema(description = "서버 상태 값", example = "UP")
        String status
) {
}
