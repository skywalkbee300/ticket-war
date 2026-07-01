package com.ticketwar.backend.notification.entity;

public enum NotificationSmsStatus {
  PENDING,
  RETRYING,
  SKIPPED,
  SENT,
  FAILED,
  PERMANENTLY_FAILED
}
