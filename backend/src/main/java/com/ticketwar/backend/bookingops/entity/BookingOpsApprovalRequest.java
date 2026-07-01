package com.ticketwar.backend.bookingops.entity;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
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
@Table(name = "booking_ops_approval_requests")
public class BookingOpsApprovalRequest {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private BookingOpsApprovalRequestType requestType;

  @Column(nullable = false, length = 120)
  private String targetId;

  @Column(nullable = false, length = 200)
  private String summary;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payload;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingOpsApprovalStatus status;

  @Column private Long requestedBy;

  @Column private Long reviewedBy;

  @Column(length = 500)
  private String reason;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column private OffsetDateTime reviewedAt;

  @Column private OffsetDateTime appliedAt;

  protected BookingOpsApprovalRequest() {}

  public static BookingOpsApprovalRequest create(
      BookingOpsApprovalRequestType requestType,
      String targetId,
      String summary,
      String payload,
      String reason,
      Long requestedBy,
      OffsetDateTime now) {
    BookingOpsApprovalRequest request = new BookingOpsApprovalRequest();
    request.requestType = requestType;
    request.targetId = targetId;
    request.summary = summary;
    request.payload = payload;
    request.reason = reason;
    request.requestedBy = requestedBy;
    request.status = BookingOpsApprovalStatus.REQUESTED;
    request.createdAt = now;
    return request;
  }

  public void approve(Long adminId, String reason, OffsetDateTime now) {
    if (status != BookingOpsApprovalStatus.REQUESTED) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "승인 대기 상태만 승인할 수 있습니다.");
    }
    this.status = BookingOpsApprovalStatus.APPROVED;
    this.reviewedBy = adminId;
    this.reviewedAt = now;
    this.reason = reason;
  }

  public void reject(Long adminId, String reason, OffsetDateTime now) {
    if (status != BookingOpsApprovalStatus.REQUESTED) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "승인 대기 상태만 반려할 수 있습니다.");
    }
    this.status = BookingOpsApprovalStatus.REJECTED;
    this.reviewedBy = adminId;
    this.reviewedAt = now;
    this.reason = reason;
  }

  public void markApplied(Long adminId, OffsetDateTime now) {
    if (status != BookingOpsApprovalStatus.APPROVED) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "승인 완료 상태만 적용할 수 있습니다.");
    }
    this.status = BookingOpsApprovalStatus.APPLIED;
    this.reviewedBy = adminId;
    this.appliedAt = now;
  }

  public Long getId() {
    return id;
  }

  public BookingOpsApprovalRequestType getRequestType() {
    return requestType;
  }

  public String getTargetId() {
    return targetId;
  }

  public String getSummary() {
    return summary;
  }

  public String getPayload() {
    return payload;
  }

  public BookingOpsApprovalStatus getStatus() {
    return status;
  }

  public Long getRequestedBy() {
    return requestedBy;
  }

  public Long getReviewedBy() {
    return reviewedBy;
  }

  public String getReason() {
    return reason;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getReviewedAt() {
    return reviewedAt;
  }

  public OffsetDateTime getAppliedAt() {
    return appliedAt;
  }
}
