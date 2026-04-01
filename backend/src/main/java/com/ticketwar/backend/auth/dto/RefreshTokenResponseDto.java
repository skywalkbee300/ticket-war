package com.ticketwar.backend.auth.dto;

public record RefreshTokenResponseDto(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
