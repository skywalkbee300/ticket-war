package com.ticketwar.backend.supportinquiry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupportInquiryAnswerRequestDto(@NotBlank @Size(max = 4000) String response) {}
