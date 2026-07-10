package com.ticketwar.backend.msa.event.consumer.dto;

import com.ticketwar.backend.msa.event.consumer.DomainEventConsumerInboxStatus;
import java.time.OffsetDateTime;

public record DomainEventConsumerInboxItemResponseDto(
    Long id,
    String eventId,
    String eventType,
    Integer eventVersion,
    String dedupeKey,
    String consumerName,
    DomainEventConsumerInboxStatus status,
    String lastError,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    OffsetDateTime processedAt) {}
