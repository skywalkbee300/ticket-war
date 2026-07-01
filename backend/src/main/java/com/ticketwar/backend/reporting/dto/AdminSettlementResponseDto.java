package com.ticketwar.backend.reporting.dto;

import java.time.OffsetDateTime;

public record AdminSettlementResponseDto(
    Long gameId,
    String status,
    String validationStatus,
    int blockingIssueCount,
    int warningIssueCount,
    String validationMessage,
    Long closedBy,
    OffsetDateTime closedAt,
    Long reopenedBy,
    OffsetDateTime reopenedAt,
    String reason,
    OffsetDateTime updatedAt) {}
