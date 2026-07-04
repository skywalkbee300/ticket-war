package com.ticketwar.backend.notification.outbox.entity;

public enum NotificationRequestStatus {
  PENDING,
  PROCESSING,
  PROCESSED,
  FAILED,
  DEAD_LETTER
}
