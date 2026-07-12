package com.ticketwar.backend.notification.outbox.dto;

import com.ticketwar.backend.notification.entity.NotificationType;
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

  public NotificationRequestPayload withRecipientContact(
      String email, String phoneNumber, OffsetDateTime contactUpdatedAt) {
    return new NotificationRequestPayload(
        userId,
        type,
        title,
        body,
        targetType,
        targetId,
        dedupeKey,
        normalize(email),
        normalize(phoneNumber),
        contactUpdatedAt);
  }

  private static String normalize(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
