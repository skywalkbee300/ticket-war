package com.ticketwar.backend.reporting.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AdminOpsReportResponseDto(
    OffsetDateTime from,
    OffsetDateTime to,
    String gameStatus,
    AdminOpsReportTotalsDto totals,
    List<AdminOpsGameReportDto> games) {}
