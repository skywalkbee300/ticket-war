package com.ticketwar.backend.groupbooking.entity;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;

@Entity
@Table(name = "group_booking_requests")
public class GroupBookingRequest extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "game_id", nullable = false)
  private Game game;

  @Column(nullable = false)
  private Integer requestedSeatCount;

  @Column(length = 30)
  private String preferredSection;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private SeatGrade preferredGrade;

  private Integer budgetPerSeat;

  @Column(nullable = false, length = 80)
  private String contactName;

  @Column(nullable = false, length = 40)
  private String contactPhone;

  @Column(length = 1000)
  private String memo;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private GroupBookingRequestStatus status;

  @Column(columnDefinition = "TEXT")
  private String assignedReservationIds;

  private OffsetDateTime assignedAt;

  private Long assignedByAdminId;

  private OffsetDateTime expiresAt;

  private OffsetDateTime rejectedAt;

  @Column(length = 500)
  private String rejectionReason;

  private OffsetDateTime canceledAt;

  @Column(length = 500)
  private String cancelReason;

  protected GroupBookingRequest() {}

  public static GroupBookingRequest create(
      Long userId,
      Game game,
      Integer requestedSeatCount,
      String preferredSection,
      SeatGrade preferredGrade,
      Integer budgetPerSeat,
      String contactName,
      String contactPhone,
      String memo) {
    GroupBookingRequest request = new GroupBookingRequest();
    request.userId = userId;
    request.game = game;
    request.requestedSeatCount = requestedSeatCount;
    request.preferredSection = preferredSection;
    request.preferredGrade = preferredGrade;
    request.budgetPerSeat = budgetPerSeat;
    request.contactName = contactName;
    request.contactPhone = contactPhone;
    request.memo = memo;
    request.status = GroupBookingRequestStatus.REQUESTED;
    return request;
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public Game getGame() {
    return game;
  }

  public Integer getRequestedSeatCount() {
    return requestedSeatCount;
  }

  public String getPreferredSection() {
    return preferredSection;
  }

  public SeatGrade getPreferredGrade() {
    return preferredGrade;
  }

  public Integer getBudgetPerSeat() {
    return budgetPerSeat;
  }

  public String getContactName() {
    return contactName;
  }

  public String getContactPhone() {
    return contactPhone;
  }

  public String getMemo() {
    return memo;
  }

  public GroupBookingRequestStatus getStatus() {
    return status;
  }

  public String getAssignedReservationIds() {
    return assignedReservationIds;
  }

  public OffsetDateTime getAssignedAt() {
    return assignedAt;
  }

  public Long getAssignedByAdminId() {
    return assignedByAdminId;
  }

  public OffsetDateTime getExpiresAt() {
    return expiresAt;
  }

  public OffsetDateTime getRejectedAt() {
    return rejectedAt;
  }

  public String getRejectionReason() {
    return rejectionReason;
  }

  public OffsetDateTime getCanceledAt() {
    return canceledAt;
  }

  public String getCancelReason() {
    return cancelReason;
  }

  public void confirmAssignment(
      Long adminId, List<Long> reservationIds, OffsetDateTime assignedAt) {
    this.status = GroupBookingRequestStatus.CONFIRMED;
    this.assignedByAdminId = adminId;
    this.assignedAt = assignedAt;
    this.expiresAt = null;
    this.assignedReservationIds = joinIds(reservationIds);
  }

  public void assignBlock(
      Long adminId,
      List<Long> reservationIds,
      OffsetDateTime assignedAt,
      OffsetDateTime expiresAt) {
    this.status = GroupBookingRequestStatus.ASSIGNED;
    this.assignedByAdminId = adminId;
    this.assignedAt = assignedAt;
    this.expiresAt = expiresAt;
    this.assignedReservationIds = joinIds(reservationIds);
  }

  public void extendBlock(OffsetDateTime expiresAt) {
    this.expiresAt = expiresAt;
  }

  public void releaseBlock() {
    this.status = GroupBookingRequestStatus.REQUESTED;
    this.assignedByAdminId = null;
    this.assignedAt = null;
    this.expiresAt = null;
    this.assignedReservationIds = null;
  }

  public void expireBlock(OffsetDateTime expiredAt) {
    this.status = GroupBookingRequestStatus.EXPIRED;
    this.expiresAt = expiredAt;
  }

  public void reject(String reason, OffsetDateTime rejectedAt) {
    this.status = GroupBookingRequestStatus.REJECTED;
    this.rejectionReason = reason;
    this.rejectedAt = rejectedAt;
  }

  public void cancel(String reason, OffsetDateTime canceledAt) {
    this.status = GroupBookingRequestStatus.CANCELED;
    this.cancelReason = reason;
    this.canceledAt = canceledAt;
  }

  private String joinIds(List<Long> reservationIds) {
    if (reservationIds == null || reservationIds.isEmpty()) {
      return null;
    }
    return String.join(",", reservationIds.stream().map(String::valueOf).toList());
  }
}
