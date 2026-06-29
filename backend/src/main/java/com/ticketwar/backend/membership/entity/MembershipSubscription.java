package com.ticketwar.backend.membership.entity;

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
@Table(name = "membership_subscriptions")
public class MembershipSubscription extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "plan_id", nullable = false)
  private MembershipPlan plan;

  @Column(nullable = false)
  private OffsetDateTime startsAt;

  @Column(nullable = false)
  private OffsetDateTime endsAt;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private MembershipSubscriptionStatus status;

  protected MembershipSubscription() {}

  private MembershipSubscription(
      Long userId,
      MembershipPlan plan,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      MembershipSubscriptionStatus status) {
    this.userId = userId;
    this.plan = plan;
    this.startsAt = startsAt;
    this.endsAt = endsAt;
    this.status = status == null ? MembershipSubscriptionStatus.ACTIVE : status;
  }

  public static MembershipSubscription create(
      Long userId, MembershipPlan plan, OffsetDateTime startsAt, OffsetDateTime endsAt) {
    return new MembershipSubscription(
        userId, plan, startsAt, endsAt, MembershipSubscriptionStatus.ACTIVE);
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public MembershipPlan getPlan() {
    return plan;
  }

  public OffsetDateTime getStartsAt() {
    return startsAt;
  }

  public OffsetDateTime getEndsAt() {
    return endsAt;
  }

  public MembershipSubscriptionStatus getStatus() {
    return status;
  }

  public boolean isActiveAt(OffsetDateTime now) {
    return status == MembershipSubscriptionStatus.ACTIVE
        && !now.isBefore(startsAt)
        && now.isBefore(endsAt);
  }
}
