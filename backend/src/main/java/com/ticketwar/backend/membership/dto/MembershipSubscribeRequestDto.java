package com.ticketwar.backend.membership.dto;

import jakarta.validation.constraints.NotBlank;

public record MembershipSubscribeRequestDto(@NotBlank String planCode) {}
