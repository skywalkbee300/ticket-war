package com.ticketwar.backend.integration.reportingservice.outbox;

public record ReportingProjectionDelivery(
    Long outboxId, ReportingProjectionType projectionType, String payloadJson) {}
