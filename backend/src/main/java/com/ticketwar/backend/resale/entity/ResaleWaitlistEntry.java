package com.ticketwar.backend.resale.entity;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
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

@Entity
@Table(name = "resale_waitlist_entries")
public class ResaleWaitlistEntry extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "game_id", nullable = false)
  private Game game;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "seat_id")
  private Seat seat;

  @Column(length = 30)
  private String preferredSection;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private SeatGrade preferredGrade;

  @Column(nullable = false)
  private Integer priorityScore = 0;

  @Column(nullable = false)
  private Integer paymentRetryCount = 0;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ResaleWaitlistStatus status;

  @Column private OffsetDateTime canceledAt;

  @Column private OffsetDateTime fulfilledAt;

  @Column private OffsetDateTime expiredAt;

  protected ResaleWaitlistEntry() {}

  public ResaleWaitlistEntry(
      Long userId,
      Game game,
      Seat seat,
      String preferredSection,
      SeatGrade preferredGrade,
      Integer priorityScore) {
    this.userId = userId;
    this.game = game;
    this.seat = seat;
    this.preferredSection = normalize(preferredSection);
    this.preferredGrade = preferredGrade;
    this.priorityScore = priorityScore == null ? 0 : priorityScore;
    this.status = ResaleWaitlistStatus.WAITING;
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

  public Seat getSeat() {
    return seat;
  }

  public String getPreferredSection() {
    return preferredSection;
  }

  public SeatGrade getPreferredGrade() {
    return preferredGrade;
  }

  public Integer getPriorityScore() {
    return priorityScore;
  }

  public Integer getPaymentRetryCount() {
    return paymentRetryCount;
  }

  public ResaleWaitlistStatus getStatus() {
    return status;
  }

  public OffsetDateTime getCanceledAt() {
    return canceledAt;
  }

  public OffsetDateTime getFulfilledAt() {
    return fulfilledAt;
  }

  public OffsetDateTime getExpiredAt() {
    return expiredAt;
  }

  public boolean isWaiting() {
    return status == ResaleWaitlistStatus.WAITING;
  }

  public boolean isOffered() {
    return status == ResaleWaitlistStatus.OFFERED;
  }

  public void markOffered() {
    this.status = ResaleWaitlistStatus.OFFERED;
  }

  public void markFulfilled(OffsetDateTime fulfilledAt) {
    this.status = ResaleWaitlistStatus.FULFILLED;
    this.fulfilledAt = fulfilledAt;
  }

  public boolean canRetryPayment(int retryLimit) {
    return paymentRetryCount < retryLimit;
  }

  public void reopenForPaymentRetry(OffsetDateTime reopenedAt) {
    this.status = ResaleWaitlistStatus.WAITING;
    this.paymentRetryCount++;
    this.fulfilledAt = null;
    this.expiredAt = null;
    this.canceledAt = null;
  }

  public void cancel(OffsetDateTime canceledAt) {
    this.status = ResaleWaitlistStatus.CANCELED;
    this.canceledAt = canceledAt;
  }

  public void expire(OffsetDateTime expiredAt) {
    this.status = ResaleWaitlistStatus.EXPIRED;
    this.expiredAt = expiredAt;
  }

  private String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
