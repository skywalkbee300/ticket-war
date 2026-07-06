package com.ticketwar.reportingservice.reporting.repository;

import java.time.OffsetDateTime;

public record ReportingSettlementRecord(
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
