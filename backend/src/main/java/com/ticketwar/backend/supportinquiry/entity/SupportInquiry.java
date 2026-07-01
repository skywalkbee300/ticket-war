package com.ticketwar.backend.supportinquiry.entity;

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
@Table(name = "support_inquiries")
public class SupportInquiry {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private SupportInquiryType type;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private SupportInquiryStatus status;

  @Column(nullable = false, length = 160)
  private String subject;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String body;

  @Column(length = 120)
  private String bookingReference;

  @Column(length = 80)
  private String ticketNumber;

  @Column(columnDefinition = "TEXT")
  private String adminResponse;

  @Column private Long answeredBy;

  @Column private OffsetDateTime answeredAt;

  @Column private OffsetDateTime closedAt;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  protected SupportInquiry() {}

  public SupportInquiry(
      Long userId,
      SupportInquiryType type,
      String subject,
      String body,
      String bookingReference,
      String ticketNumber,
      OffsetDateTime now) {
    this.userId = userId;
    this.type = type;
    this.status = SupportInquiryStatus.RECEIVED;
    this.subject = subject;
    this.body = body;
    this.bookingReference = normalizeOptional(bookingReference);
    this.ticketNumber = normalizeOptional(ticketNumber);
    this.createdAt = now;
    this.updatedAt = now;
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public SupportInquiryType getType() {
    return type;
  }

  public SupportInquiryStatus getStatus() {
    return status;
  }

  public String getSubject() {
    return subject;
  }

  public String getBody() {
    return body;
  }

  public String getBookingReference() {
    return bookingReference;
  }

  public String getTicketNumber() {
    return ticketNumber;
  }

  public String getAdminResponse() {
    return adminResponse;
  }

  public Long getAnsweredBy() {
    return answeredBy;
  }

  public OffsetDateTime getAnsweredAt() {
    return answeredAt;
  }

  public OffsetDateTime getClosedAt() {
    return closedAt;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }

  public void answer(Long adminId, String response, OffsetDateTime answeredAt) {
    this.status = SupportInquiryStatus.ANSWERED;
    this.adminResponse = response;
    this.answeredBy = adminId;
    this.answeredAt = answeredAt;
    this.closedAt = null;
    this.updatedAt = answeredAt;
  }

  public void changeStatus(SupportInquiryStatus status, OffsetDateTime updatedAt) {
    this.status = status;
    if (status == SupportInquiryStatus.CLOSED) {
      this.closedAt = updatedAt;
    } else {
      this.closedAt = null;
    }
    this.updatedAt = updatedAt;
  }

  private String normalizeOptional(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
