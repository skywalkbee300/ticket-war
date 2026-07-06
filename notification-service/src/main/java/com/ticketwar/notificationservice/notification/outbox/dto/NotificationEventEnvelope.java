package com.ticketwar.notificationservice.notification.outbox.dto;

import java.time.OffsetDateTime;

public record NotificationEventEnvelope(
    String eventId,
    String eventType,
    Integer eventVersion,
    String aggregateType,
    String aggregateId,
    String dedupeKey,
    OffsetDateTime occurredAt,
    String traceId,
    NotificationRequestPayload payload) {}
