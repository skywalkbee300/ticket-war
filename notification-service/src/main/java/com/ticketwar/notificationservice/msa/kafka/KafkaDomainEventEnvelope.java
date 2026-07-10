package com.ticketwar.notificationservice.msa.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.OffsetDateTime;

public record KafkaDomainEventEnvelope(
    String eventId,
    String eventType,
    Integer eventVersion,
    OffsetDateTime occurredAt,
    String producer,
    String aggregateType,
    String aggregateId,
    String dedupeKey,
    String traceId,
    JsonNode payload) {}
