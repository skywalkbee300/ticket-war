package com.ticketwar.backend.integration.reporting.projection;

import java.time.OffsetDateTime;

public record ReportingSettlementSnapshot(
    Long gameId, String status, String validationStatus, OffsetDateTime closedAt) {}
