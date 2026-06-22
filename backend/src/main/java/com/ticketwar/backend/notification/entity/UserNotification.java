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

  public void markRead(OffsetDateTime readAt) {
    if (read) {
      return;
    }
    this.read = true;
    this.readAt = readAt;
  }
}
