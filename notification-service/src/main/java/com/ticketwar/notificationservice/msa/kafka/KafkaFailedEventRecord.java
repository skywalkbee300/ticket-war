package com.ticketwar.notificationservice.msa.kafka;

import java.time.OffsetDateTime;

public record KafkaFailedEventRecord(
    Long id,
    String eventId,
    String eventType,
    Integer eventVersion,
    String aggregateType,
    String aggregateId,
    String dedupeKey,
    String consumerName,
    KafkaFailedEventStatus status,
    String traceId,
    String payloadJson,
    String rawMessage,
    String errorMessage,
    Integer failureCount,
    Integer retryCount,
    OffsetDateTime lastFailedAt,
    OffsetDateTime lastRetriedAt,
    OffsetDateTime resolvedAt,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {}
