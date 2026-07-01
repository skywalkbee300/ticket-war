package com.ticketwar.backend.bookingops.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminApprovalRequestDto(
    @NotBlank @Size(max = 40) String requestType,
    @NotBlank @Size(max = 120) String targetId,
    @NotBlank @Size(max = 200) String summary,
    @NotBlank @Size(max = 10000) String payload,
    @Size(max = 500) String reason) {}
