package com.ticketwar.backend.resale.entity;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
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

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ResaleWaitlistStatus status;

  @Column private OffsetDateTime canceledAt;

  @Column private OffsetDateTime fulfilledAt;

  @Column private OffsetDateTime expiredAt;

  protected ResaleWaitlistEntry() {}

  public ResaleWaitlistEntry(Long userId, Game game, Seat seat) {
    this.userId = userId;
    this.game = game;
    this.seat = seat;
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

  public void cancel(OffsetDateTime canceledAt) {
    this.status = ResaleWaitlistStatus.CANCELED;
    this.canceledAt = canceledAt;
  }

  public void expire(OffsetDateTime expiredAt) {
    this.status = ResaleWaitlistStatus.EXPIRED;
    this.expiredAt = expiredAt;
  }
}
