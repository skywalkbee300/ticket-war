package com.ticketwar.reservationservice.reservation.service;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchResponseDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldRequestDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationGamePaymentPolicy;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Internal contract used by payment-service while Payment owns the public checkout API. Reservation
 * remains the source of truth for holds and the payment policy snapshot.
 */
@Service
public class PaymentEntryReservationService {
  private final com.ticketwar.reservationservice.coupon.CouponService coupons;

  private final ReservationHoldService reservationHoldService;
  private final ReservationOperationService reservationOperationService;
  private final ReservationCommandStore commandStore;
  private final Clock clock;

  @org.springframework.beans.factory.annotation.Autowired
  public PaymentEntryReservationService(
      ReservationHoldService reservationHoldService,
      ReservationOperationService reservationOperationService,
      ReservationCommandStore commandStore,
      Clock clock,
      com.ticketwar.reservationservice.coupon.CouponService coupons) {
    this.reservationHoldService = reservationHoldService;
    this.reservationOperationService = reservationOperationService;
    this.commandStore = commandStore;
    this.clock = clock;
    this.coupons = coupons;
  }

  public PaymentEntryReservationService(
      ReservationHoldService holds,
      ReservationOperationService operations,
      ReservationCommandStore store,
      Clock clock) {
    this(holds, operations, store, clock, null);
  }

  @Transactional
  public PaymentEntryReservationBatchResponseDto prepareHeldBatch(
      PaymentEntryReservationBatchRequestDto request) {
    var ids = new java.util.HashSet<Long>();
    var held = new java.util.ArrayList<ReservationRecord>();
    for (var item : request.items()) {
      if (item.reservationId() == null || !ids.add(item.reservationId())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Unique existing holds are required.");
      }
      var hold =
          commandStore
              .findByIdForUpdate(item.reservationId())
              .orElseThrow(
                  () ->
                      new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found."));
      if (!hold.userId().equals(request.userId())
          || !hold.gameId().equals(request.gameId())
          || !hold.seatId().equals(item.seatId())) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found.");
      }
      if ((hold.status() != ReservationStatus.HOLDING
              && hold.status() != ReservationStatus.PAYMENT_PENDING)
          || hold.holdExpiresAt() == null
          || !OffsetDateTime.now(clock).isBefore(hold.holdExpiresAt())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment hold expired.");
      }
      if (coupons == null && !hold.priceSnapshot().equals(item.expectedAmount())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation price changed.");
      }
      String ticketType = item.ticketType() == null ? hold.ticketType() : item.ticketType();
      String deliveryMethod =
          item.deliveryMethod() == null ? hold.deliveryMethod() : item.deliveryMethod();
      if (!java.util.Set.of("ADULT", "YOUTH", "CHILD", "SENIOR", "DISABLED", "MERIT")
              .contains(ticketType)
          || !java.util.Set.of("MOBILE_QR", "PAPER_PICKUP", "BOX_OFFICE_PAPER")
              .contains(deliveryMethod)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Invalid ticket or delivery option.");
      }
      if (coupons == null
          && item.promotionCode() != null
          && !item.promotionCode().isBlank()
          && !item.promotionCode().equals(hold.promotionCode())) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Coupon policy is not configured for this reservation.");
      }
      held.add(hold);
      if (coupons == null)
        commandStore.updateCheckoutOptions(
            hold.reservationId(), ticketType, deliveryMethod, OffsetDateTime.now(clock));
    }
    if (coupons != null) {
      if (held.stream().anyMatch(h -> h.status() == ReservationStatus.PAYMENT_PENDING)) {
        for (int i = 0; i < held.size(); i++) {
          var h = held.get(i);
          var item = request.items().get(i);
          String ticketType = item.ticketType() == null ? h.ticketType() : item.ticketType();
          String deliveryMethod =
              item.deliveryMethod() == null ? h.deliveryMethod() : item.deliveryMethod();
          if (h.status() != ReservationStatus.PAYMENT_PENDING
              || !java.util.Objects.equals(h.priceSnapshot(), item.expectedAmount())
              || !java.util.Objects.equals(h.ticketType(), ticketType)
              || !com.ticketwar.reservationservice.coupon.CouponService.normalize(h.promotionCode())
                  .equals(
                      com.ticketwar.reservationservice.coupon.CouponService.normalize(
                          item.promotionCode())))
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "An existing checkout cannot be repriced. Return to seat selection first.");
          if (!java.util.Objects.equals(h.deliveryMethod(), deliveryMethod)) {
            boolean requiresProof =
                coupons.policies().stream()
                    .filter(policy -> policy.ticketType().equals(h.ticketType()))
                    .map(
                        com.ticketwar.reservationservice.coupon.CouponService.DiscountPolicy
                            ::requiresProof)
                    .findFirst()
                    .orElse(!"ADULT".equals(h.ticketType()));
            if (requiresProof && !"PAPER_PICKUP".equals(deliveryMethod)) {
              throw new ResponseStatusException(
                  HttpStatus.BAD_REQUEST, "This discount requires proof and paper pickup.");
            }
            // Delivery is not part of the frozen price and must not renew the hold.
            commandStore.updateCheckoutOptions(
                h.reservationId(), h.ticketType(), deliveryMethod, OffsetDateTime.now(clock));
          }
        }
        return new PaymentEntryReservationBatchResponseDto(
            request.items().stream()
                .map(item -> getOwned(request.userId(), item.reservationId()))
                .toList());
      }
      var first = request.items().getFirst();
      if (request.items().stream()
          .anyMatch(
              item ->
                  !java.util.Objects.equals(item.ticketType(), first.ticketType())
                      || !java.util.Objects.equals(item.deliveryMethod(), first.deliveryMethod())
                      || !com.ticketwar.reservationservice.coupon.CouponService.normalize(
                              item.promotionCode())
                          .equals(
                              com.ticketwar.reservationservice.coupon.CouponService.normalize(
                                  first.promotionCode()))))
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "One discount target and coupon per order are required.");
      var quote =
          coupons.price(
              request.userId(),
              held,
              first.ticketType() == null ? held.getFirst().ticketType() : first.ticketType(),
              first.promotionCode(),
              first.deliveryMethod() == null
                  ? held.getFirst().deliveryMethod()
                  : first.deliveryMethod(),
              false);
      for (int i = 0; i < request.items().size(); i++) {
        if (!java.util.Objects.equals(
            request.items().get(i).expectedAmount(), quote.items().get(i).amount()))
          throw new ResponseStatusException(
              HttpStatus.CONFLICT, "Price changed. Review the latest discount quote.");
      }
      coupons.price(
          request.userId(),
          held,
          first.ticketType() == null ? held.getFirst().ticketType() : first.ticketType(),
          first.promotionCode(),
          first.deliveryMethod() == null
              ? held.getFirst().deliveryMethod()
              : first.deliveryMethod(),
          true);
    }
    for (var hold : held)
      reservationOperationService.markPaymentPendingForUser(request.userId(), hold.reservationId());
    return new PaymentEntryReservationBatchResponseDto(
        request.items().stream()
            .map(item -> getOwned(request.userId(), item.reservationId()))
            .toList());
  }

  @Transactional
  public PaymentEntryReservationResponseDto prepare(PaymentEntryReservationRequestDto request) {
    var hold =
        reservationHoldService.hold(
            request.userId(),
            new ReservationHoldRequestDto(
                request.gameId(),
                request.seatId(),
                request.ticketType(),
                request.promotionCode(),
                request.deliveryMethod(),
                request.expectedAmount()),
            null);
    reservationOperationService.markPaymentPendingForUser(request.userId(), hold.reservationId());
    return getOwned(request.userId(), hold.reservationId());
  }

  @Transactional
  public PaymentEntryReservationBatchResponseDto prepareBatch(
      PaymentEntryReservationBatchRequestDto request) {
    var holds =
        reservationHoldService.holdBatchItems(
            request.userId(),
            request.gameId(),
            request.items().stream()
                .map(
                    item ->
                        new ReservationHoldService.HoldItem(
                            item.seatId(),
                            item.ticketType(),
                            item.promotionCode(),
                            item.deliveryMethod(),
                            item.expectedAmount()))
                .toList(),
            null);
    return new PaymentEntryReservationBatchResponseDto(
        holds.holds().stream()
            .map(
                hold -> {
                  reservationOperationService.markPaymentPendingForUser(
                      request.userId(), hold.reservationId());
                  return getOwned(request.userId(), hold.reservationId());
                })
            .toList());
  }

  @Transactional(readOnly = true)
  public PaymentEntryReservationResponseDto getOwned(Long userId, Long reservationId) {
    ReservationRecord reservation =
        commandStore
            .findById(reservationId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found."));
    if (!reservation.userId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found.");
    }
    ReservationGamePaymentPolicy policy =
        commandStore.findGamePaymentPolicy(reservation.gameId()).orElse(null);
    OffsetDateTime refundableUntil =
        policy == null
            ? null
            : policy.startsAt().minusMinutes(policy.cancellationDeadlineMinutesBeforeGame());
    return new PaymentEntryReservationResponseDto(
        reservation.reservationId(),
        reservation.userId(),
        reservation.gameId(),
        reservation.seatId(),
        reservation.priceSnapshot(),
        reservation.status().name(),
        reservation.seatStatus(),
        reservation.holdExpiresAt(),
        reservation.bookingChannel(),
        reservation.bookingAudienceType(),
        reservation.ticketType(),
        reservation.deliveryMethod(),
        refundableUntil,
        policy != null && policy.settlementClosed());
  }

  @Transactional
  public void release(Long userId, List<Long> reservationIds, String traceId) {
    for (Long reservationId : reservationIds) {
      reservationOperationService.releaseHoldForUser(userId, reservationId, traceId);
    }
  }
}
