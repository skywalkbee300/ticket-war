package com.ticketwar.backend.auth.dto;

public record SignupResponseDto(
        Long userId,
        String email,
        String role
) {
}
