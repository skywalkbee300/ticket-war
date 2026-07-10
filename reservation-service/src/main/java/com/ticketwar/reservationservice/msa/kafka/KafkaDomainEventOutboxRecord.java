package com.ticketwar.reservationservice.msa.kafka;

import java.time.OffsetDateTime;

public record KafkaDomainEventOutboxRecord(
    Long id,
    String eventId,
    String eventType,
    Integer eventVersion,
    String aggregateId,
    String dedupeKey,
    String payloadJson,
    Integer attemptCount,
    OffsetDateTime createdAt) {}
