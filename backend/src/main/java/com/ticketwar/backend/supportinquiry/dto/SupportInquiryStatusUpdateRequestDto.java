package com.ticketwar.backend.supportinquiry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupportInquiryStatusUpdateRequestDto(
    @NotBlank String status, @Size(max = 500) String reason) {}
