package com.ticketwar.backend.supportinquiry.dto;

import java.time.OffsetDateTime;

public record SupportInquiryItemResponseDto(
    Long inquiryId,
    Long userId,
    String type,
    String status,
    String subject,
    String body,
    String bookingReference,
    String ticketNumber,
    String adminResponse,
    Long answeredBy,
    OffsetDateTime answeredAt,
    OffsetDateTime closedAt,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {}
