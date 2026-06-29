package com.ticketwar.backend.resale.entity;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.global.entity.BaseTimeEntity;
import com.ticketwar.backend.reservation.entity.Reservation;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "resale_offers")
public class ResaleOffer extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "waitlist_entry_id", nullable = false)
  private ResaleWaitlistEntry waitlistEntry;

  @Column(nullable = false)
  private Long userId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "game_id", nullable = false)
  private Game game;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "seat_id", nullable = false)
  private Seat seat;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "reservation_id")
  private Reservation reservation;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ResaleOfferStatus status;

  @Column(nullable = false)
  private OffsetDateTime offeredAt;

  @Column(nullable = false)
  private OffsetDateTime expiresAt;

  @Column private OffsetDateTime respondedAt;

  protected ResaleOffer() {}

  public ResaleOffer(
      ResaleWaitlistEntry waitlistEntry,
      Long userId,
      Game game,
      Seat seat,
      OffsetDateTime offeredAt,
      OffsetDateTime expiresAt) {
    this.waitlistEntry = waitlistEntry;
    this.userId = userId;
    this.game = game;
    this.seat = seat;
    this.status = ResaleOfferStatus.OFFERED;
    this.offeredAt = offeredAt;
    this.expiresAt = expiresAt;
  }

  public Long getId() {
    return id;
  }

  public ResaleWaitlistEntry getWaitlistEntry() {
    return waitlistEntry;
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

  public Reservation getReservation() {
    return reservation;
  }

  public ResaleOfferStatus getStatus() {
    return status;
  }

  public OffsetDateTime getOfferedAt() {
    return offeredAt;
  }

  public OffsetDateTime getExpiresAt() {
    return expiresAt;
  }

  public OffsetDateTime getRespondedAt() {
    return respondedAt;
  }

  public boolean isOffered() {
    return status == ResaleOfferStatus.OFFERED;
  }

  public boolean isExpired(OffsetDateTime now) {
    return isOffered() && !expiresAt.isAfter(now);
  }

  public void accept(Reservation reservation, OffsetDateTime acceptedAt) {
    this.status = ResaleOfferStatus.ACCEPTED;
    this.reservation = reservation;
    this.respondedAt = acceptedAt;
  }

  public void decline(OffsetDateTime declinedAt) {
    this.status = ResaleOfferStatus.DECLINED;
    this.respondedAt = declinedAt;
  }

  public void expire(OffsetDateTime expiredAt) {
    this.status = ResaleOfferStatus.EXPIRED;
    this.respondedAt = expiredAt;
  }

  public void cancel(OffsetDateTime canceledAt) {
    this.status = ResaleOfferStatus.CANCELED;
    this.respondedAt = canceledAt;
  }
}
