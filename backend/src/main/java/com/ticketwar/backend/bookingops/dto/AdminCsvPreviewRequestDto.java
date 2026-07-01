package com.ticketwar.backend.bookingops.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminCsvPreviewRequestDto(
    @NotBlank @Size(max = 40) String jobType,
    @NotBlank @Size(max = 200) String fileName,
    @NotBlank @Size(max = 50000) String content) {}
