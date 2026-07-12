package com.ticketwar.notificationservice.msa.kafka;

import java.time.OffsetDateTime;

public record KafkaFailedEventDetailResponse(
    Long id,
    String eventId,
    String eventType,
    Integer eventVersion,
    String aggregateType,
    String aggregateId,
    String dedupeKey,
    String consumerName,
    String status,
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
    OffsetDateTime updatedAt) {

  static KafkaFailedEventDetailResponse from(KafkaFailedEventRecord record) {
    return new KafkaFailedEventDetailResponse(
        record.id(),
        record.eventId(),
        record.eventType(),
        record.eventVersion(),
        record.aggregateType(),
        record.aggregateId(),
        record.dedupeKey(),
        record.consumerName(),
        record.status().name(),
        record.traceId(),
        record.payloadJson(),
        record.rawMessage(),
        record.errorMessage(),
        record.failureCount(),
        record.retryCount(),
        record.lastFailedAt(),
        record.lastRetriedAt(),
        record.resolvedAt(),
        record.createdAt(),
        record.updatedAt());
  }
}
