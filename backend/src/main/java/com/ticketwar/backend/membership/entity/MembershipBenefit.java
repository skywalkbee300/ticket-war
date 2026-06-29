package com.ticketwar.backend.membership.entity;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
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
@Table(name = "membership_benefits")
public class MembershipBenefit extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "plan_id", nullable = false)
  private MembershipPlan plan;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingAudienceType audienceType;

  @Column private Long gameId;

  @Column private OffsetDateTime startsAt;

  @Column private OffsetDateTime endsAt;

  @Column(nullable = false)
  private Boolean active;

  protected MembershipBenefit() {}

  private MembershipBenefit(
      MembershipPlan plan,
      BookingAudienceType audienceType,
      Long gameId,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    this.plan = plan;
    this.audienceType = audienceType == null ? BookingAudienceType.PRESALE : audienceType;
    this.gameId = gameId;
    this.startsAt = startsAt;
    this.endsAt = endsAt;
    this.active = active == null ? Boolean.TRUE : active;
  }

  public static MembershipBenefit create(
      MembershipPlan plan,
      BookingAudienceType audienceType,
      Long gameId,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    return new MembershipBenefit(plan, audienceType, gameId, startsAt, endsAt, active);
  }

  public Long getId() {
    return id;
  }

  public MembershipPlan getPlan() {
    return plan;
  }

  public BookingAudienceType getAudienceType() {
    return audienceType;
  }

  public Long getGameId() {
    return gameId;
  }

  public OffsetDateTime getStartsAt() {
    return startsAt;
  }

  public OffsetDateTime getEndsAt() {
    return endsAt;
  }

  public Boolean getActive() {
    return active;
  }

  public boolean isActiveAt(Long targetGameId, OffsetDateTime now) {
    boolean gameMatches = gameId == null || gameId.equals(targetGameId);
    boolean started = startsAt == null || !now.isBefore(startsAt);
    boolean notEnded = endsAt == null || now.isBefore(endsAt);
    return Boolean.TRUE.equals(active) && gameMatches && started && notEnded;
  }
}
