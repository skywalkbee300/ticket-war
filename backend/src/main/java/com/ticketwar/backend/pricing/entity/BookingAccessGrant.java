package com.ticketwar.backend.pricing.entity;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.global.entity.BaseTimeEntity;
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
@Table(name = "booking_access_grants")
public class BookingAccessGrant extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @Column private Long gameId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingAudienceType audienceType;

  @Column(nullable = false)
  private OffsetDateTime startsAt;

  @Column(nullable = false)
  private OffsetDateTime endsAt;

  @Column(nullable = false)
  private Boolean active;

  protected BookingAccessGrant() {}

  private BookingAccessGrant(
      Long userId,
      Long gameId,
      BookingAudienceType audienceType,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    update(userId, gameId, audienceType, startsAt, endsAt, active);
  }

  public static BookingAccessGrant create(
      Long userId,
      Long gameId,
      BookingAudienceType audienceType,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    return new BookingAccessGrant(userId, gameId, audienceType, startsAt, endsAt, active);
  }

  public void update(
      Long userId,
      Long gameId,
      BookingAudienceType audienceType,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    this.userId = userId;
    this.gameId = gameId;
    this.audienceType = audienceType == null ? BookingAudienceType.PRESALE : audienceType;
    this.startsAt = startsAt;
    this.endsAt = endsAt;
    this.active = active == null ? Boolean.TRUE : active;
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public Long getGameId() {
    return gameId;
  }

  public BookingAudienceType getAudienceType() {
    return audienceType;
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
    return Boolean.TRUE.equals(active)
        && gameMatches
        && !now.isBefore(startsAt)
        && now.isBefore(endsAt);
  }
}
