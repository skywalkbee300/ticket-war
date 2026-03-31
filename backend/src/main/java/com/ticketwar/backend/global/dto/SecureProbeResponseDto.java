package com.ticketwar.backend.global.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SecureProbeResponseDto(
        @Schema(description = "인증 성공 메시지", example = "authenticated")
        String message
) {
}
