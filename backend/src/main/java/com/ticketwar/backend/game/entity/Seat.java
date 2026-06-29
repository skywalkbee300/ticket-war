package com.ticketwar.backend.game.entity;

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
import jakarta.persistence.Version;

@Entity
@Table(name = "seats")
public class Seat extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "game_id", nullable = false)
  private Game game;

  @Column(nullable = false, length = 30)
  private String section;

  @Column(nullable = false, length = 20)
  private String rowLabel;

  @Column(nullable = false)
  private Integer seatNumber;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private SeatGrade grade;

  @Column(nullable = false)
  private Integer price;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private SeatStatus status;

  @Version
  @Column(nullable = false)
  private Long version;

  protected Seat() {}

  public static Seat create(
      Game game,
      String section,
      String rowLabel,
      Integer seatNumber,
      SeatGrade grade,
      Integer price,
      SeatStatus status) {
    Seat seat = new Seat();
    seat.game = game;
    seat.section = section;
    seat.rowLabel = rowLabel;
    seat.seatNumber = seatNumber;
    seat.grade = grade;
    seat.price = price;
    seat.status = status;
    return seat;
  }

  public Long getId() {
    return id;
  }

  public Game getGame() {
    return game;
  }

  public String getSection() {
    return section;
  }

  public String getRowLabel() {
    return rowLabel;
  }

  public Integer getSeatNumber() {
    return seatNumber;
  }

  public SeatGrade getGrade() {
    return grade;
  }

  public Integer getPrice() {
    return price;
  }

  public SeatStatus getStatus() {
    return status;
  }

  public Long getVersion() {
    return version;
  }

  public void markHeld() {
    this.status = SeatStatus.HELD;
  }

  public void markAvailable() {
    this.status = SeatStatus.AVAILABLE;
  }

  public void markAdminHeld() {
    this.status = SeatStatus.ADMIN_HELD;
  }

  public void markBooked() {
    this.status = SeatStatus.BOOKED;
  }

  public void updateInventoryInfo(
      String section, String rowLabel, Integer seatNumber, SeatGrade grade, Integer price) {
    this.section = section;
    this.rowLabel = rowLabel;
    this.seatNumber = seatNumber;
    this.grade = grade;
    this.price = price;
  }

  public void updatePrice(Integer price) {
    this.price = price;
  }
}
