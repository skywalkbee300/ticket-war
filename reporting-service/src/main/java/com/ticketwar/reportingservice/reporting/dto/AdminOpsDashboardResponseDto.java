package com.ticketwar.reportingservice.reporting.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AdminOpsDashboardResponseDto(
    OffsetDateTime generatedAt,
    AdminOpsDashboardMoneyDto money,
    AdminOpsDashboardQueueDto queue,
    AdminOpsDashboardFailureDto failures,
    List<AdminOpsDashboardOpenStatusDto> games,
    List<AdminOpsDashboardMetricDto> metrics) {}
