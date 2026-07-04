package com.ticketwar.backend.reservation.entity;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.global.entity.BaseTimeEntity;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.service.PricingQuote;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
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
@Table(name = "reservations")
public class Reservation extends BaseTimeEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "game_id", nullable = false)
  private Game game;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "seat_id", nullable = false)
  private Seat seat;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ReservationStatus status;

  @Column private OffsetDateTime holdExpiresAt;

  @Column private OffsetDateTime confirmedAt;

  @Column private OffsetDateTime cancelledAt;

  @Column private String failureReason;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingChannel bookingChannel = BookingChannel.ONLINE;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private BookingAudienceType bookingAudienceType = BookingAudienceType.GENERAL;

  @Column private Integer priceSnapshot;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private TicketType ticketType = TicketType.ADULT;

  @Column(nullable = false)
  private Integer basePriceSnapshot;

  @Column(nullable = false)
  private Integer discountAmountSnapshot = 0;

  @Column(length = 120)
  private String pricingPolicyName;

  @Column(length = 60)
  private String promotionCode;

  @Column(nullable = false)
  private Integer promotionDiscountAmountSnapshot = 0;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private TicketDeliveryMethod deliveryMethod = TicketDeliveryMethod.MOBILE_QR;

  protected Reservation() {}

  public Reservation(
      Long userId, Game game, Seat seat, ReservationStatus status, OffsetDateTime holdExpiresAt) {
    this(userId, game, seat, status, holdExpiresAt, BookingChannel.ONLINE, seat.getPrice());
  }

  public Reservation(
      Long userId,
      Game game,
      Seat seat,
      ReservationStatus status,
      OffsetDateTime holdExpiresAt,
      BookingChannel bookingChannel,
      Integer priceSnapshot) {
    this(
        userId,
        game,
        seat,
        status,
        holdExpiresAt,
        bookingChannel,
        BookingAudienceType.GENERAL,
        priceSnapshot);
  }

  public Reservation(
      Long userId,
      Game game,
      Seat seat,
      ReservationStatus status,
      OffsetDateTime holdExpiresAt,
      BookingChannel bookingChannel,
      BookingAudienceType bookingAudienceType,
      Integer priceSnapshot) {
    this(
        userId,
        game,
        seat,
        status,
        holdExpiresAt,
        bookingChannel,
        bookingAudienceType,
        priceSnapshot,
        priceSnapshot,
        0,
        TicketType.ADULT,
        null);
  }

  public Reservation(
      Long userId,
      Game game,
      Seat seat,
      ReservationStatus status,
      OffsetDateTime holdExpiresAt,
      BookingChannel bookingChannel,
      BookingAudienceType bookingAudienceType,
      PricingQuote pricingQuote) {
    this(
        userId,
        game,
        seat,
        status,
        holdExpiresAt,
        bookingChannel,
        bookingAudienceType,
        pricingQuote.finalPrice(),
        pricingQuote.basePrice(),
        pricingQuote.discountAmount(),
        pricingQuote.ticketType(),
        pricingQuote.policyName(),
        null,
        0,
        null);
  }

  public Reservation(
      Long userId,
      Game game,
      Seat seat,
      ReservationStatus status,
      OffsetDateTime holdExpiresAt,
      BookingChannel bookingChannel,
      BookingAudienceType bookingAudienceType,
      PricingQuote pricingQuote,
      String promotionCode,
      Integer promotionDiscountAmountSnapshot,
      TicketDeliveryMethod deliveryMethod) {
    this(
        userId,
        game,
        seat,
        status,
        holdExpiresAt,
        bookingChannel,
        bookingAudienceType,
        pricingQuote.finalPrice(),
        pricingQuote.basePrice(),
        pricingQuote.discountAmount(),
        pricingQuote.ticketType(),
        pricingQuote.policyName(),
        promotionCode,
        promotionDiscountAmountSnapshot,
        deliveryMethod);
  }

  public Reservation(
      Long userId,
      Game game,
      Seat seat,
      ReservationStatus status,
      OffsetDateTime holdExpiresAt,
      BookingChannel bookingChannel,
      BookingAudienceType bookingAudienceType,
      Integer priceSnapshot,
      Integer basePriceSnapshot,
      Integer discountAmountSnapshot,
      TicketType ticketType,
      String pricingPolicyName) {
    this(
        userId,
        game,
        seat,
        status,
        holdExpiresAt,
        bookingChannel,
        bookingAudienceType,
        priceSnapshot,
        basePriceSnapshot,
        discountAmountSnapshot,
        ticketType,
        pricingPolicyName,
        null,
        0,
        null);
  }

  public Reservation(
      Long userId,
      Game game,
      Seat seat,
      ReservationStatus status,
      OffsetDateTime holdExpiresAt,
      BookingChannel bookingChannel,
      BookingAudienceType bookingAudienceType,
      Integer priceSnapshot,
      Integer basePriceSnapshot,
      Integer discountAmountSnapshot,
      TicketType ticketType,
      String pricingPolicyName,
      String promotionCode,
      Integer promotionDiscountAmountSnapshot,
      TicketDeliveryMethod deliveryMethod) {
    this.userId = userId;
    this.game = game;
    this.seat = seat;
    this.status = status;
    this.holdExpiresAt = holdExpiresAt;
    this.bookingChannel = bookingChannel == null ? BookingChannel.ONLINE : bookingChannel;
    this.bookingAudienceType =
        bookingAudienceType == null ? BookingAudienceType.GENERAL : bookingAudienceType;
    this.priceSnapshot = priceSnapshot == null ? seat.getPrice() : priceSnapshot;
    this.basePriceSnapshot = basePriceSnapshot == null ? this.priceSnapshot : basePriceSnapshot;
    this.discountAmountSnapshot = discountAmountSnapshot == null ? 0 : discountAmountSnapshot;
    this.ticketType = ticketType == null ? TicketType.ADULT : ticketType;
    this.pricingPolicyName = pricingPolicyName;
    this.promotionCode = normalizePromotionCode(promotionCode);
    this.promotionDiscountAmountSnapshot =
        promotionDiscountAmountSnapshot == null ? 0 : promotionDiscountAmountSnapshot;
    this.deliveryMethod =
        deliveryMethod == null
            ? TicketDeliveryMethod.defaultFor(this.bookingChannel)
            : deliveryMethod;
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

  public ReservationStatus getStatus() {
    return status;
  }

  public OffsetDateTime getHoldExpiresAt() {
    return holdExpiresAt;
  }

  public OffsetDateTime getConfirmedAt() {
    return confirmedAt;
  }

  public OffsetDateTime getCancelledAt() {
    return cancelledAt;
  }

  public String getFailureReason() {
    return failureReason;
  }

  public BookingChannel getBookingChannel() {
    return bookingChannel;
  }

  public BookingAudienceType getBookingAudienceType() {
    return bookingAudienceType;
  }

  public Integer getPriceSnapshot() {
    return priceSnapshot;
  }

  public TicketType getTicketType() {
    return ticketType;
  }

  public Integer getBasePriceSnapshot() {
    return basePriceSnapshot;
  }

  public Integer getDiscountAmountSnapshot() {
    return discountAmountSnapshot;
  }

  public String getPricingPolicyName() {
    return pricingPolicyName;
  }

  public String getPromotionCode() {
    return promotionCode;
  }

  public Integer getPromotionDiscountAmountSnapshot() {
    return promotionDiscountAmountSnapshot;
  }

  public TicketDeliveryMethod getDeliveryMethod() {
    return deliveryMethod == null
        ? TicketDeliveryMethod.defaultFor(bookingChannel)
        : deliveryMethod;
  }

  public void updateCommercialOptions(
      PricingQuote pricingQuote,
      String promotionCode,
      Integer promotionDiscountAmountSnapshot,
      TicketDeliveryMethod deliveryMethod) {
    assertTransitionAllowed(this.status == ReservationStatus.HOLDING);
    this.priceSnapshot = pricingQuote.finalPrice();
    this.basePriceSnapshot = pricingQuote.basePrice();
    this.discountAmountSnapshot = pricingQuote.discountAmount();
    this.ticketType =
        pricingQuote.ticketType() == null ? TicketType.ADULT : pricingQuote.ticketType();
    this.pricingPolicyName = pricingQuote.policyName();
    this.promotionCode = normalizePromotionCode(promotionCode);
    this.promotionDiscountAmountSnapshot =
        promotionDiscountAmountSnapshot == null ? 0 : promotionDiscountAmountSnapshot;
    this.deliveryMethod =
        deliveryMethod == null
            ? TicketDeliveryMethod.defaultFor(this.bookingChannel)
            : deliveryMethod;
  }

  public void markPaymentPending() {
    markPaymentPending(null);
  }

  public void markPaymentPending(OffsetDateTime checkoutExpiresAt) {
    assertTransitionAllowed(this.status == ReservationStatus.HOLDING);
    this.status = ReservationStatus.PAYMENT_PENDING;
    if (checkoutExpiresAt != null
        && (this.holdExpiresAt == null || checkoutExpiresAt.isAfter(this.holdExpiresAt))) {
      this.holdExpiresAt = checkoutExpiresAt;
    }
  }

  public void extendHoldUntil(OffsetDateTime expiresAt) {
    assertTransitionAllowed(
        this.status == ReservationStatus.HOLDING
            || this.status == ReservationStatus.PAYMENT_PENDING);
    if (expiresAt != null
        && (this.holdExpiresAt == null || expiresAt.isAfter(this.holdExpiresAt))) {
      this.holdExpiresAt = expiresAt;
    }
  }

  public void confirm() {
    assertTransitionAllowed(this.status == ReservationStatus.PAYMENT_PENDING);
    this.status = ReservationStatus.CONFIRMED;
    this.confirmedAt = OffsetDateTime.now();
    this.holdExpiresAt = null;
    this.cancelledAt = null;
    this.failureReason = null;
  }

  public void fail(String reason) {
    assertTransitionAllowed(this.status == ReservationStatus.PAYMENT_PENDING);
    this.status = ReservationStatus.FAILED;
    this.holdExpiresAt = null;
    this.failureReason = reason;
  }

  public boolean isExpired(OffsetDateTime now) {
    return holdExpiresAt != null && holdExpiresAt.isBefore(now);
  }

  public void expire() {
    assertTransitionAllowed(
        this.status == ReservationStatus.HOLDING
            || this.status == ReservationStatus.PAYMENT_PENDING);
    this.status = ReservationStatus.EXPIRED;
    this.holdExpiresAt = null;
  }

  public void cancel() {
    assertTransitionAllowed(
        this.status == ReservationStatus.HOLDING
            || this.status == ReservationStatus.PAYMENT_PENDING
            || this.status == ReservationStatus.CONFIRMED);
    this.status = ReservationStatus.CANCELLED;
    this.cancelledAt = OffsetDateTime.now();
    this.holdExpiresAt = null;
    this.failureReason = null;
  }

  private void assertTransitionAllowed(boolean allowed) {
    if (!allowed) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_INVALID_STATE_TRANSITION);
    }
  }

  private String normalizePromotionCode(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim().toUpperCase();
  }
}
