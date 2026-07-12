package com.ticketwar.notificationservice.notification.outbox.dto;

import com.ticketwar.notificationservice.notification.entity.NotificationType;
import java.time.OffsetDateTime;

public record NotificationRequestPayload(
    Long userId,
    NotificationType type,
    String title,
    String body,
    String targetType,
    String targetId,
    String dedupeKey,
    String recipientEmail,
    String recipientPhoneNumber,
    OffsetDateTime recipientContactUpdatedAt) {

  public NotificationRequestPayload(
      Long userId,
      NotificationType type,
      String title,
      String body,
      String targetType,
      String targetId,
      String dedupeKey) {
    this(userId, type, title, body, targetType, targetId, dedupeKey, null, null, null);
  }
}
