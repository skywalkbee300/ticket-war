package com.ticketwar.backend.integration.reportingservice;

import java.time.OffsetDateTime;

public record ExternalReportingOperationalProjectionRequest(
    String source, long failureCount, long pendingCount, OffsetDateTime updatedAt) {}
