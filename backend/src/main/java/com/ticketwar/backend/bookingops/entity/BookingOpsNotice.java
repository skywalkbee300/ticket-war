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
@Table(name = "booking_ops_notices")
public class BookingOpsNotice {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120)
  private String title;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String message;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingOpsNoticeTargetScreen targetScreen;

  @Column(nullable = false)
  private int priority;

  @Column(nullable = false)
  private OffsetDateTime startsAt;

  @Column(nullable = false)
  private OffsetDateTime endsAt;

  @Column(nullable = false)
  private boolean active;

  @Column private Long createdBy;

  @Column private Long updatedBy;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  protected BookingOpsNotice() {}

  public static BookingOpsNotice create(
      String title,
      String message,
      BookingOpsNoticeTargetScreen targetScreen,
      int priority,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      boolean active,
      Long adminId,
      OffsetDateTime now) {
    BookingOpsNotice notice = new BookingOpsNotice();
    notice.title = title;
    notice.message = message;
    notice.targetScreen = targetScreen;
    notice.priority = priority;
    notice.startsAt = startsAt;
    notice.endsAt = endsAt;
    notice.active = active;
    notice.createdBy = adminId;
    notice.updatedBy = adminId;
    notice.createdAt = now;
    notice.updatedAt = now;
    return notice;
  }

  public void update(
      String title,
      String message,
      BookingOpsNoticeTargetScreen targetScreen,
      int priority,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      boolean active,
      Long adminId,
      OffsetDateTime now) {
    this.title = title;
    this.message = message;
    this.targetScreen = targetScreen;
    this.priority = priority;
    this.startsAt = startsAt;
    this.endsAt = endsAt;
    this.active = active;
    this.updatedBy = adminId;
    this.updatedAt = now;
  }

  public Long getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public String getMessage() {
    return message;
  }

  public BookingOpsNoticeTargetScreen getTargetScreen() {
    return targetScreen;
  }

  public int getPriority() {
    return priority;
  }

  public OffsetDateTime getStartsAt() {
    return startsAt;
  }

  public OffsetDateTime getEndsAt() {
    return endsAt;
  }

  public boolean isActive() {
    return active;
  }

  public Long getCreatedBy() {
    return createdBy;
  }

  public Long getUpdatedBy() {
    return updatedBy;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }
}
