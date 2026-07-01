package com.ticketwar.backend.pricing.entity;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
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
import java.util.Locale;

@Entity
@Table(name = "promotion_codes")
public class PromotionCode extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 60, unique = true)
  private String code;

  @Column(nullable = false, length = 120)
  private String name;

  @Column private Long gameId;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private BookingChannel bookingChannel;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private TicketType ticketType;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private DiscountType discountType;

  @Column(nullable = false)
  private Integer discountValue;

  @Column private OffsetDateTime startsAt;

  @Column private OffsetDateTime endsAt;

  @Column(nullable = false)
  private Boolean active;

  protected PromotionCode() {}

  private PromotionCode(
      String code,
      String name,
      Long gameId,
      BookingChannel bookingChannel,
      TicketType ticketType,
      DiscountType discountType,
      Integer discountValue,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    update(
        code,
        name,
        gameId,
        bookingChannel,
        ticketType,
        discountType,
        discountValue,
        startsAt,
        endsAt,
        active);
  }

  public static PromotionCode create(
      String code,
      String name,
      Long gameId,
      BookingChannel bookingChannel,
      TicketType ticketType,
      DiscountType discountType,
      Integer discountValue,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    return new PromotionCode(
        code,
        name,
        gameId,
        bookingChannel,
        ticketType,
        discountType,
        discountValue,
        startsAt,
        endsAt,
        active);
  }

  public void update(
      String code,
      String name,
      Long gameId,
      BookingChannel bookingChannel,
      TicketType ticketType,
      DiscountType discountType,
      Integer discountValue,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      Boolean active) {
    this.code = normalizeCode(code);
    this.name = normalizeName(name);
    this.gameId = gameId;
    this.bookingChannel = bookingChannel;
    this.ticketType = ticketType;
    this.discountType = discountType == null ? DiscountType.NONE : discountType;
    this.discountValue = discountValue == null ? 0 : discountValue;
    this.startsAt = startsAt;
    this.endsAt = endsAt;
    this.active = active == null ? Boolean.TRUE : active;
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public Long getGameId() {
    return gameId;
  }

  public BookingChannel getBookingChannel() {
    return bookingChannel;
  }

  public TicketType getTicketType() {
    return ticketType;
  }

  public DiscountType getDiscountType() {
    return discountType;
  }

  public Integer getDiscountValue() {
    return discountValue;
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

  public boolean isActiveAt(OffsetDateTime now) {
    return Boolean.TRUE.equals(active)
        && (startsAt == null || !now.isBefore(startsAt))
        && (endsAt == null || now.isBefore(endsAt));
  }

  public boolean matches(Game game, Seat seat, BookingChannel channel, TicketType ticketType) {
    if (gameId != null && (game == null || !gameId.equals(game.getId()))) {
      return false;
    }
    if (bookingChannel != null && bookingChannel != channel) {
      return false;
    }
    return this.ticketType == null || this.ticketType == ticketType;
  }

  private String normalizeCode(String value) {
    if (value == null || value.isBlank()) {
      return "";
    }
    return value.trim().toUpperCase(Locale.ROOT);
  }

  private String normalizeName(String value) {
    if (value == null || value.isBlank()) {
      return "Unnamed promotion";
    }
    return value.trim();
  }
}
