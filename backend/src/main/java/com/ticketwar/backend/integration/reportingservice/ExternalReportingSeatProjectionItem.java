package com.ticketwar.backend.integration.reportingservice;

import java.time.OffsetDateTime;

public record ExternalReportingSeatProjectionItem(
    Long seatId, Long gameId, String seatGrade, String status, OffsetDateTime updatedAt) {}
