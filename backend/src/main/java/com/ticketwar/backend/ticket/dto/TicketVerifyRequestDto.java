package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record TicketVerifyRequestDto(
    @NotBlank @Schema(description = "스캔한 QR 서명 토큰", example = "ticket-qr-token-example")
        String qrToken,
    @Schema(description = "검표 게이트", example = "GATE-A") String gate) {}
