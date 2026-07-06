package com.ticketwar.notificationservice.notification.entity;

public enum NotificationSmsStatus {
  PENDING,
  RETRYING,
  SKIPPED,
  SENT,
  FAILED,
  PERMANENTLY_FAILED
}
