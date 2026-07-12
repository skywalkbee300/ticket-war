package com.ticketwar.notificationservice.msa.kafka;

import java.time.OffsetDateTime;

public record KafkaFailedEventSummaryResponse(
    Long id,
    String eventId,
    String eventType,
    String aggregateType,
    String aggregateId,
    String consumerName,
    String status,
    String traceId,
    String errorMessage,
    Integer failureCount,
    Integer retryCount,
    OffsetDateTime lastFailedAt,
    OffsetDateTime lastRetriedAt,
    OffsetDateTime resolvedAt,
    OffsetDateTime updatedAt) {

  static KafkaFailedEventSummaryResponse from(KafkaFailedEventRecord record) {
    return new KafkaFailedEventSummaryResponse(
        record.id(),
        record.eventId(),
        record.eventType(),
        record.aggregateType(),
        record.aggregateId(),
        record.consumerName(),
        record.status().name(),
        record.traceId(),
        record.errorMessage(),
        record.failureCount(),
        record.retryCount(),
        record.lastFailedAt(),
        record.lastRetriedAt(),
        record.resolvedAt(),
        record.updatedAt());
  }
}
