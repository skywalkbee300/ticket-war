package com.ticketwar.reportingservice.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.OffsetDateTime;

public record ReportingOperationalProjectionRequestDto(
    @NotBlank String source,
    @PositiveOrZero long failureCount,
    @PositiveOrZero long pendingCount,
    @NotNull OffsetDateTime updatedAt) {}
