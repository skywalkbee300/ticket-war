package com.ticketwar.backend.integration.notificationservice.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "notification_preference_projection_outbox")
public class NotificationPreferenceProjectionOutbox {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payloadJson;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private NotificationPreferenceProjectionOutboxStatus status;

  @Column(nullable = false)
  private int attemptCount;

  private OffsetDateTime nextRetryAt;

  @Column(length = 500)
  private String lastError;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  private OffsetDateTime processedAt;

  protected NotificationPreferenceProjectionOutbox() {}

  public NotificationPreferenceProjectionOutbox(
      Long userId, String payloadJson, OffsetDateTime createdAt) {
    this.userId = userId;
    this.payloadJson = payloadJson;
    this.status = NotificationPreferenceProjectionOutboxStatus.PENDING;
    this.nextRetryAt = createdAt;
    this.createdAt = createdAt;
    this.updatedAt = createdAt;
  }

  public boolean isProcessable(OffsetDateTime now) {
    return (status == NotificationPreferenceProjectionOutboxStatus.PENDING
            || status == NotificationPreferenceProjectionOutboxStatus.FAILED)
        && (nextRetryAt == null || !nextRetryAt.isAfter(now));
  }

  public boolean isProcessing() {
    return status == NotificationPreferenceProjectionOutboxStatus.PROCESSING;
  }

  public void markProcessing(OffsetDateTime now) {
    status = NotificationPreferenceProjectionOutboxStatus.PROCESSING;
    updatedAt = now;
  }

  public void markProcessed(OffsetDateTime now) {
    status = NotificationPreferenceProjectionOutboxStatus.PROCESSED;
    processedAt = now;
    nextRetryAt = null;
    lastError = null;
    updatedAt = now;
  }

  public void markFailed(
      String failureMessage, OffsetDateTime now, int maxRetryCount, long retryDelaySeconds) {
    attemptCount++;
    lastError = truncate(failureMessage);
    updatedAt = now;
    if (attemptCount >= Math.max(1, maxRetryCount)) {
      status = NotificationPreferenceProjectionOutboxStatus.DEAD_LETTER;
      nextRetryAt = null;
      return;
    }
    status = NotificationPreferenceProjectionOutboxStatus.FAILED;
    nextRetryAt = now.plusSeconds(Math.max(1, retryDelaySeconds));
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public String getPayloadJson() {
    return payloadJson;
  }

  public NotificationPreferenceProjectionOutboxStatus getStatus() {
    return status;
  }

  public int getAttemptCount() {
    return attemptCount;
  }

  public String getLastError() {
    return lastError;
  }

  private String truncate(String value) {
    if (value == null || value.isBlank()) {
      return "Notification preference projection delivery failed.";
    }
    String normalized = value.trim();
    return normalized.length() <= 500 ? normalized : normalized.substring(0, 500);
  }
}
