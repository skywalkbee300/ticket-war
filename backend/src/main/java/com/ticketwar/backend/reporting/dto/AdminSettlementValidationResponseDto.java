package com.ticketwar.backend.reporting.dto;

import java.util.List;

public record AdminSettlementValidationResponseDto(
    Long gameId,
    String validationStatus,
    int blockingIssueCount,
    int warningIssueCount,
    List<AdminSettlementValidationIssueDto> issues) {}
