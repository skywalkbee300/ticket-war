package com.ticketwar.notificationservice.notification.outbox.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "notification_request_outbox")
public class NotificationRequestOutbox {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 80, unique = true)
  private String eventId;

  @Column(nullable = false, length = 80)
  private String eventType;

  @Column(nullable = false)
  private Integer eventVersion;

  @Column(nullable = false, length = 80)
  private String sourceType;

  @Column(nullable = false, length = 160)
  private String sourceId;

  @Column(nullable = false, length = 220, unique = true)
  private String dedupeKey;

  @Column(length = 80)
  private String traceId;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payloadJson;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private NotificationRequestStatus status;

  @Column(nullable = false)
  private Integer attemptCount;

  @Column private OffsetDateTime nextRetryAt;

  @Column(length = 500)
  private String lastError;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  @Column private OffsetDateTime processedAt;

  protected NotificationRequestOutbox() {}

  public NotificationRequestOutbox(
      String sourceType,
      String sourceId,
      String dedupeKey,
      String traceId,
      String payloadJson,
      OffsetDateTime createdAt) {
    this.eventId = UUID.randomUUID().toString();
    this.eventType = "notification.send.requested.v1";
    this.eventVersion = 1;
    this.sourceType = sourceType;
    this.sourceId = sourceId;
    this.dedupeKey = dedupeKey;
    this.traceId = normalizeTraceId(traceId);
    this.payloadJson = payloadJson;
    this.status = NotificationRequestStatus.PENDING;
    this.attemptCount = 0;
    this.nextRetryAt = createdAt;
    this.createdAt = createdAt;
    this.updatedAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public String getEventId() {
    return eventId;
  }

  public String getEventType() {
    return eventType;
  }

  public Integer getEventVersion() {
    return eventVersion;
  }

  public String getSourceType() {
    return sourceType;
  }

  public String getSourceId() {
    return sourceId;
  }

  public String getDedupeKey() {
    return dedupeKey;
  }

  public String getTraceId() {
    return traceId;
  }

  public String getPayloadJson() {
    return payloadJson;
  }

  public NotificationRequestStatus getStatus() {
    return status;
  }

  public Integer getAttemptCount() {
    return attemptCount;
  }

  public OffsetDateTime getNextRetryAt() {
    return nextRetryAt;
  }

  public String getLastError() {
    return lastError;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getProcessedAt() {
    return processedAt;
  }

  public boolean isProcessable(OffsetDateTime now, OffsetDateTime processingStaleBefore) {
    if (status == NotificationRequestStatus.PROCESSING) {
      return updatedAt != null && !updatedAt.isAfter(processingStaleBefore);
    }
    return (status == NotificationRequestStatus.PENDING
            || status == NotificationRequestStatus.FAILED)
        && (nextRetryAt == null || !nextRetryAt.isAfter(now));
  }

  public void markProcessing(OffsetDateTime now) {
    this.status = NotificationRequestStatus.PROCESSING;
    this.updatedAt = now;
  }

  public void markProcessed(OffsetDateTime now) {
    this.status = NotificationRequestStatus.PROCESSED;
    this.processedAt = now;
    this.nextRetryAt = null;
    this.lastError = null;
    this.updatedAt = now;
  }

  public void markFailed(
      String failureMessage, OffsetDateTime failedAt, int maxRetryCount, long retryDelaySeconds) {
    this.attemptCount = currentAttemptCount() + 1;
    this.lastError = truncateFailureMessage(failureMessage);
    this.updatedAt = failedAt;
    if (this.attemptCount >= Math.max(1, maxRetryCount)) {
      this.status = NotificationRequestStatus.DEAD_LETTER;
      this.nextRetryAt = null;
      return;
    }
    this.status = NotificationRequestStatus.FAILED;
    this.nextRetryAt = failedAt.plusSeconds(Math.max(1, retryDelaySeconds));
  }

  private int currentAttemptCount() {
    return attemptCount == null ? 0 : attemptCount;
  }

  private String normalizeTraceId(String traceId) {
    if (traceId == null || traceId.isBlank()) {
      return null;
    }
    String normalized = traceId.trim();
    if (normalized.length() <= 80) {
      return normalized;
    }
    return normalized.substring(0, 80);
  }

  private String truncateFailureMessage(String failureMessage) {
    if (failureMessage == null || failureMessage.isBlank()) {
      return "Notification request processing failed.";
    }
    String normalized = failureMessage.trim();
    if (normalized.length() <= 500) {
      return normalized;
    }
    return normalized.substring(0, 500);
  }
}
