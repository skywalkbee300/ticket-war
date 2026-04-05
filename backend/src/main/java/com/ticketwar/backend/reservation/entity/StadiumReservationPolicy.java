package com.ticketwar.backend.reservation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "stadium_reservation_policies")
public class StadiumReservationPolicy {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120, unique = true)
  private String stadiumName;

  @Column(nullable = false)
  private int maxTicketsPerUserPerGame;

  @Column(nullable = false)
  private long openMinutesBeforeGame;

  @Column(nullable = false)
  private long closeMinutesBeforeGame;

  @Column(nullable = false)
  private long cancellationDeadlineMinutesBeforeGame;

  @Column(nullable = false)
  private Long updatedBy;

  @Column(nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  protected StadiumReservationPolicy() {}

  private StadiumReservationPolicy(
      String stadiumName,
      int maxTicketsPerUserPerGame,
      long openMinutesBeforeGame,
      long closeMinutesBeforeGame,
      long cancellationDeadlineMinutesBeforeGame,
      Long updatedBy,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {
    this.stadiumName = stadiumName;
    this.maxTicketsPerUserPerGame = maxTicketsPerUserPerGame;
    this.openMinutesBeforeGame = openMinutesBeforeGame;
    this.closeMinutesBeforeGame = closeMinutesBeforeGame;
    this.cancellationDeadlineMinutesBeforeGame = cancellationDeadlineMinutesBeforeGame;
    this.updatedBy = updatedBy;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public static StadiumReservationPolicy create(
      String stadiumName,
      int maxTicketsPerUserPerGame,
      long openMinutesBeforeGame,
      long closeMinutesBeforeGame,
      long cancellationDeadlineMinutesBeforeGame,
      Long updatedBy) {
    OffsetDateTime now = OffsetDateTime.now();
    return new StadiumReservationPolicy(
        stadiumName,
        maxTicketsPerUserPerGame,
        openMinutesBeforeGame,
        closeMinutesBeforeGame,
        cancellationDeadlineMinutesBeforeGame,
        updatedBy,
        now,
        now);
  }

  public void update(
      int maxTicketsPerUserPerGame,
      long openMinutesBeforeGame,
      long closeMinutesBeforeGame,
      long cancellationDeadlineMinutesBeforeGame,
      Long updatedBy) {
    this.maxTicketsPerUserPerGame = maxTicketsPerUserPerGame;
    this.openMinutesBeforeGame = openMinutesBeforeGame;
    this.closeMinutesBeforeGame = closeMinutesBeforeGame;
    this.cancellationDeadlineMinutesBeforeGame = cancellationDeadlineMinutesBeforeGame;
    this.updatedBy = updatedBy;
    this.updatedAt = OffsetDateTime.now();
  }

  public Long getId() {
    return id;
  }

  public String getStadiumName() {
    return stadiumName;
  }

  public int getMaxTicketsPerUserPerGame() {
    return maxTicketsPerUserPerGame;
  }

  public long getOpenMinutesBeforeGame() {
    return openMinutesBeforeGame;
  }

  public long getCloseMinutesBeforeGame() {
    return closeMinutesBeforeGame;
  }

  public long getCancellationDeadlineMinutesBeforeGame() {
    return cancellationDeadlineMinutesBeforeGame;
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
