package com.ticketwar.reportingservice.reporting.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record ReportingSeatProjectionRequestDto(
    @NotEmpty List<@Valid ReportingSeatProjectionItemDto> seats) {}
