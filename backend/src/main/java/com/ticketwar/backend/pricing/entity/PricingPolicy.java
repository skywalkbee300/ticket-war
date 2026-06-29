package com.ticketwar.backend.pricing.entity;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "pricing_policies")
public class PricingPolicy extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120)
  private String name;

  @Column private Long gameId;

  @Column(length = 30)
  private String section;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private SeatGrade grade;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private BookingChannel bookingChannel;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private TicketType ticketType;

  @Column private Integer basePriceOverride;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private DiscountType discountType;

  @Column(nullable = false)
  private Integer discountValue;

  @Column(nullable = false)
  private Boolean active;

  @Column(nullable = false)
  private Integer priority;

  protected PricingPolicy() {}

  private PricingPolicy(
      String name,
      Long gameId,
      String section,
      SeatGrade grade,
      BookingChannel bookingChannel,
      TicketType ticketType,
      Integer basePriceOverride,
      DiscountType discountType,
      Integer discountValue,
      Boolean active,
      Integer priority) {
    update(
        name,
        gameId,
        section,
        grade,
        bookingChannel,
        ticketType,
        basePriceOverride,
        discountType,
        discountValue,
        active,
        priority);
  }

  public static PricingPolicy create(
      String name,
      Long gameId,
      String section,
      SeatGrade grade,
      BookingChannel bookingChannel,
      TicketType ticketType,
      Integer basePriceOverride,
      DiscountType discountType,
      Integer discountValue,
      Boolean active,
      Integer priority) {
    return new PricingPolicy(
        name,
        gameId,
        section,
        grade,
        bookingChannel,
        ticketType,
        basePriceOverride,
        discountType,
        discountValue,
        active,
        priority);
  }

  public void update(
      String name,
      Long gameId,
      String section,
      SeatGrade grade,
      BookingChannel bookingChannel,
      TicketType ticketType,
      Integer basePriceOverride,
      DiscountType discountType,
      Integer discountValue,
      Boolean active,
      Integer priority) {
    this.name = normalizeName(name);
    this.gameId = gameId;
    this.section = normalizeSection(section);
    this.grade = grade;
    this.bookingChannel = bookingChannel;
    this.ticketType = ticketType == null ? TicketType.ADULT : ticketType;
    this.basePriceOverride = basePriceOverride;
    this.discountType = discountType == null ? DiscountType.NONE : discountType;
    this.discountValue = discountValue == null ? 0 : discountValue;
    this.active = active == null ? Boolean.TRUE : active;
    this.priority = priority == null ? 0 : priority;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public Long getGameId() {
    return gameId;
  }

  public String getSection() {
    return section;
  }

  public SeatGrade getGrade() {
    return grade;
  }

  public BookingChannel getBookingChannel() {
    return bookingChannel;
  }

  public TicketType getTicketType() {
    return ticketType;
  }

  public Integer getBasePriceOverride() {
    return basePriceOverride;
  }

  public DiscountType getDiscountType() {
    return discountType;
  }

  public Integer getDiscountValue() {
    return discountValue;
  }

  public Boolean getActive() {
    return active;
  }

  public Integer getPriority() {
    return priority;
  }

  private String normalizeName(String value) {
    if (value == null || value.isBlank()) {
      return "Unnamed pricing policy";
    }
    return value.trim();
  }

  private String normalizeSection(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
