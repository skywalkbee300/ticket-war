package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import java.time.OffsetDateTime;

public record ReservationRecord(
    Long reservationId,
    Long userId,
    Long gameId,
    Long seatId,
    ReservationStatus status,
    String seatStatus,
    OffsetDateTime holdExpiresAt,
    OffsetDateTime confirmedAt,
    OffsetDateTime cancelledAt,
    String failureReason,
    String bookingChannel,
    String bookingAudienceType,
    Integer priceSnapshot,
    Integer basePriceSnapshot,
    Integer discountAmountSnapshot,
    String pricingPolicyName,
    String promotionCode,
    Integer promotionDiscountAmountSnapshot,
    String ticketType,
    String deliveryMethod) {

  public ReservationRecord(
      Long reservationId,
      Long userId,
      Long gameId,
      Long seatId,
      ReservationStatus status,
      String seatStatus,
      OffsetDateTime holdExpiresAt,
      OffsetDateTime confirmedAt,
      OffsetDateTime cancelledAt,
      String failureReason,
      String bookingChannel,
      String bookingAudienceType,
      Integer priceSnapshot,
      String ticketType,
      String deliveryMethod) {
    this(
        reservationId,
        userId,
        gameId,
        seatId,
        status,
        seatStatus,
        holdExpiresAt,
        confirmedAt,
        cancelledAt,
        failureReason,
        bookingChannel,
        bookingAudienceType,
        priceSnapshot,
        priceSnapshot,
        0,
        null,
        null,
        0,
        ticketType,
        deliveryMethod);
  }
}
