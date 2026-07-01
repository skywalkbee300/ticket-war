package com.ticketwar.backend.notification.entity;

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
@Table(name = "user_notifications")
public class UserNotification {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private NotificationType type;

  @Column(nullable = false, length = 160)
  private String title;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String body;

  @Column(length = 80)
  private String targetType;

  @Column(length = 160)
  private String targetId;

  @Column(nullable = false, length = 220, unique = true)
  private String dedupeKey;

  @Column(nullable = false)
  private boolean read;

  @Column private OffsetDateTime readAt;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private NotificationEmailStatus emailStatus;

  @Column private OffsetDateTime emailSentAt;

  @Column(length = 500)
  private String emailFailureMessage;

  @Column(nullable = false)
  private Integer emailRetryCount;

  @Column private OffsetDateTime emailNextAttemptAt;

  @Column private OffsetDateTime emailLastAttemptAt;

  protected UserNotification() {}

  public UserNotification(
      Long userId,
      NotificationType type,
      String title,
      String body,
      String targetType,
      String targetId,
      String dedupeKey,
      OffsetDateTime createdAt) {
    this.userId = userId;
    this.type = type;
    this.title = title;
    this.body = body;
    this.targetType = targetType;
    this.targetId = targetId;
    this.dedupeKey = dedupeKey;
    this.createdAt = createdAt;
    this.read = false;
    this.emailStatus = NotificationEmailStatus.PENDING;
    this.emailRetryCount = 0;
    this.emailNextAttemptAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public NotificationType getType() {
    return type;
  }

  public String getTitle() {
    return title;
  }

  public String getBody() {
    return body;
  }

  public String getTargetType() {
    return targetType;
  }

  public String getTargetId() {
    return targetId;
  }

  public String getDedupeKey() {
    return dedupeKey;
  }

  public boolean isRead() {
    return read;
  }

  public OffsetDateTime getReadAt() {
    return readAt;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public NotificationEmailStatus getEmailStatus() {
    return emailStatus;
  }

  public OffsetDateTime getEmailSentAt() {
    return emailSentAt;
  }

  public String getEmailFailureMessage() {
    return emailFailureMessage;
  }

  public Integer getEmailRetryCount() {
    return emailRetryCount;
  }

  public OffsetDateTime getEmailNextAttemptAt() {
    return emailNextAttemptAt;
  }

  public OffsetDateTime getEmailLastAttemptAt() {
    return emailLastAttemptAt;
  }

  public void markRead(OffsetDateTime readAt) {
    if (read) {
      return;
    }
    this.read = true;
    this.readAt = readAt;
  }

  public void markEmailSkipped() {
    this.emailStatus = NotificationEmailStatus.SKIPPED;
    this.emailSentAt = null;
    this.emailFailureMessage = null;
    this.emailNextAttemptAt = null;
  }

  public void markEmailSent(OffsetDateTime sentAt) {
    this.emailStatus = NotificationEmailStatus.SENT;
    this.emailSentAt = sentAt;
    this.emailFailureMessage = null;
    this.emailLastAttemptAt = sentAt;
    this.emailNextAttemptAt = null;
  }

  public void markEmailFailed(
      String failureMessage, OffsetDateTime failedAt, int maxRetryCount, long retryDelaySeconds) {
    this.emailRetryCount = currentRetryCount() + 1;
    this.emailLastAttemptAt = failedAt;
    this.emailSentAt = null;
    this.emailFailureMessage = truncateFailureMessage(failureMessage);
    if (this.emailRetryCount >= maxRetryCount) {
      this.emailStatus = NotificationEmailStatus.PERMANENTLY_FAILED;
      this.emailNextAttemptAt = null;
      return;
    }
    this.emailStatus = NotificationEmailStatus.RETRYING;
    this.emailNextAttemptAt = failedAt.plusSeconds(Math.max(1, retryDelaySeconds));
  }

  public void markEmailManualRetryRequested(OffsetDateTime requestedAt) {
    if (this.emailStatus == NotificationEmailStatus.SENT
        || this.emailStatus == NotificationEmailStatus.SKIPPED) {
      return;
    }
    this.emailStatus = NotificationEmailStatus.PENDING;
    this.emailNextAttemptAt = requestedAt;
  }

  private String truncateFailureMessage(String failureMessage) {
    if (failureMessage == null || failureMessage.isBlank()) {
      return "Email delivery failed.";
    }
    String normalized = failureMessage.trim();
    if (normalized.length() <= 500) {
      return normalized;
    }
    return normalized.substring(0, 500);
  }

  private int currentRetryCount() {
    return emailRetryCount == null ? 0 : emailRetryCount;
  }
}
