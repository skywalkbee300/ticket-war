package com.ticketwar.backend.notification.entity;

public enum NotificationEmailStatus {
  PENDING,
  RETRYING,
  SKIPPED,
  SENT,
  FAILED,
  PERMANENTLY_FAILED
}
