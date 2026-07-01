package com.ticketwar.backend.bookingops.dto;

import java.time.OffsetDateTime;

public record AdminApprovalResponseDto(
    Long approvalId,
    String requestType,
    String targetId,
    String summary,
    String payload,
    String status,
    Long requestedBy,
    Long reviewedBy,
    String reason,
    OffsetDateTime createdAt,
    OffsetDateTime reviewedAt,
    OffsetDateTime appliedAt) {}
