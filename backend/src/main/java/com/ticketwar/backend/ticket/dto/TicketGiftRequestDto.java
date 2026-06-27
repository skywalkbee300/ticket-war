package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TicketGiftRequestDto(
    @Schema(description = "선물 받을 사용자 이메일", example = "friend@example.com")
        @NotBlank
        @Email
        @Size(max = 120)
        String recipientEmail,
    @Schema(description = "선물 메시지", example = "즐겁게 보고 와!") @Size(max = 255) String message) {}
