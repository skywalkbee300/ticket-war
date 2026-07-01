package com.ticketwar.backend.supportinquiry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SupportInquiryCreateRequestDto(
    @NotNull String type,
    @NotBlank @Size(max = 160) String subject,
    @NotBlank @Size(max = 4000) String body,
    @Size(max = 120) String bookingReference,
    @Size(max = 80) String ticketNumber) {}
