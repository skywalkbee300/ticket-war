package com.ticketwar.backend.integration.notificationservice.outbox;

public record NotificationPreferenceProjectionDelivery(
    Long outboxId, Long userId, String payloadJson) {}
