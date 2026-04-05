package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record TicketVerifyRequestDto(
    @NotBlank
        @Schema(
            description = "스캔한 QR 서명 토큰",
            example = "eyJ2IjoxLCJ0biI6InRrX2FiYyIsIm4iOiJu...signature")
        String qrToken,
    @Schema(description = "검표 게이트", example = "GATE-A") String gate) {}
