package com.ticketwar.backend.bookingops.entity;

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
@Table(name = "booking_ops_contents")
public class BookingOpsContent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private BookingOpsContentType contentType;

  @Column(nullable = false, length = 120)
  private String contentKey;

  @Column(nullable = false, length = 160)
  private String title;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String body;

  @Column(length = 500)
  private String imageUrl;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingOpsNoticeTargetScreen targetScreen;

  @Column(nullable = false)
  private int priority;

  @Column(nullable = false)
  private boolean active;

  @Column private Long createdBy;

  @Column private Long updatedBy;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  protected BookingOpsContent() {}

  public static BookingOpsContent create(
      BookingOpsContentType contentType,
      String contentKey,
      String title,
      String body,
      String imageUrl,
      BookingOpsNoticeTargetScreen targetScreen,
      int priority,
      boolean active,
      Long adminId,
      OffsetDateTime now) {
    BookingOpsContent content = new BookingOpsContent();
    content.contentType = contentType;
    content.contentKey = contentKey;
    content.title = title;
    content.body = body;
    content.imageUrl = imageUrl;
    content.targetScreen = targetScreen;
    content.priority = priority;
    content.active = active;
    content.createdBy = adminId;
    content.updatedBy = adminId;
    content.createdAt = now;
    content.updatedAt = now;
    return content;
  }

  public void update(
      BookingOpsContentType contentType,
      String contentKey,
      String title,
      String body,
      String imageUrl,
      BookingOpsNoticeTargetScreen targetScreen,
      int priority,
      boolean active,
      Long adminId,
      OffsetDateTime now) {
    this.contentType = contentType;
    this.contentKey = contentKey;
    this.title = title;
    this.body = body;
    this.imageUrl = imageUrl;
    this.targetScreen = targetScreen;
    this.priority = priority;
    this.active = active;
    this.updatedBy = adminId;
    this.updatedAt = now;
  }

  public Long getId() {
    return id;
  }

  public BookingOpsContentType getContentType() {
    return contentType;
  }

  public String getContentKey() {
    return contentKey;
  }

  public String getTitle() {
    return title;
  }

  public String getBody() {
    return body;
  }

  public String getImageUrl() {
    return imageUrl;
  }

  public BookingOpsNoticeTargetScreen getTargetScreen() {
    return targetScreen;
  }

  public int getPriority() {
    return priority;
  }

  public boolean isActive() {
    return active;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }
}
