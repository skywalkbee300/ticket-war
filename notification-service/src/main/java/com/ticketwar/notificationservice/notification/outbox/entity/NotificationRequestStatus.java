package com.ticketwar.notificationservice.notification.outbox.entity;

public enum NotificationRequestStatus {
  PENDING,
  PROCESSING,
  PROCESSED,
  FAILED,
  DEAD_LETTER
}
