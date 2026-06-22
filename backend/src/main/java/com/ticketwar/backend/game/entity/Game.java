package com.ticketwar.backend.game.entity;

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
@Table(name = "games")
public class Game extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 100)
  private String homeTeam;

  @Column(nullable = false, length = 100)
  private String awayTeam;

  @Column(nullable = false)
  private OffsetDateTime startsAt;

  @Column(nullable = false, length = 120)
  private String stadiumName;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private GameStatus status = GameStatus.SCHEDULED;

  @Column(length = 500)
  private String statusReason;

  protected Game() {}

  public static Game create(
      String homeTeam, String awayTeam, OffsetDateTime startsAt, String stadiumName) {
    Game game = new Game();
    game.homeTeam = homeTeam;
    game.awayTeam = awayTeam;
    game.startsAt = startsAt;
    game.stadiumName = stadiumName;
    game.status = GameStatus.SCHEDULED;
    return game;
  }

  public Long getId() {
    return id;
  }

  public String getHomeTeam() {
    return homeTeam;
  }

  public String getAwayTeam() {
    return awayTeam;
  }

  public OffsetDateTime getStartsAt() {
    return startsAt;
  }

  public String getStadiumName() {
    return stadiumName;
  }

  public GameStatus getStatus() {
    return status;
  }

  public String getStatusReason() {
    return statusReason;
  }

  public void updateBasicInfo(
      String homeTeam, String awayTeam, OffsetDateTime startsAt, String stadiumName) {
    this.homeTeam = homeTeam;
    this.awayTeam = awayTeam;
    this.startsAt = startsAt;
    this.stadiumName = stadiumName;
  }

  public void markScheduled(String reason) {
    this.status = GameStatus.SCHEDULED;
    this.statusReason = reason;
  }

  public void postpone(OffsetDateTime startsAt, String reason) {
    this.startsAt = startsAt;
    this.status = GameStatus.POSTPONED;
    this.statusReason = reason;
  }

  public void cancel(String reason) {
    this.status = GameStatus.CANCELED;
    this.statusReason = reason;
  }
}
