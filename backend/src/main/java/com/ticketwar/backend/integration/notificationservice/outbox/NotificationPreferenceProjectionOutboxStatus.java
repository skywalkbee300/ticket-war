package com.ticketwar.backend.integration.notificationservice.outbox;

public enum NotificationPreferenceProjectionOutboxStatus {
  PENDING,
  PROCESSING,
  FAILED,
  PROCESSED,
  DEAD_LETTER
}
