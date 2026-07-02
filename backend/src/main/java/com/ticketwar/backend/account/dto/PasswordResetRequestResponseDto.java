package com.ticketwar.backend.account.dto;

public record PasswordResetRequestResponseDto(boolean accepted, long expiresInSeconds) {}
