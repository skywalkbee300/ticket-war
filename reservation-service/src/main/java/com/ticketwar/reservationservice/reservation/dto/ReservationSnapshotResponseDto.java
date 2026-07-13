package com.ticketwar.reservationservice.reservation.dto;

import java.time.OffsetDateTime;

public record ReservationSnapshotResponseDto(
    Long reservationId,
    Long userId,
    Long gameId,
    Long seatId,
    String status,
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

  public ReservationSnapshotResponseDto(
      Long reservationId,
      Long userId,
      Long gameId,
      Long seatId,
      String status,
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
