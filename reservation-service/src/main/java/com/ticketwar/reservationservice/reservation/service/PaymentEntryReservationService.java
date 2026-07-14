package com.ticketwar.reservationservice.reservation.service;

import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchRequestDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationBatchResponseDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldRequestDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationGamePaymentPolicy;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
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

  private final ReservationHoldService reservationHoldService;
  private final ReservationOperationService reservationOperationService;
  private final ReservationCommandStore commandStore;

  public PaymentEntryReservationService(
      ReservationHoldService reservationHoldService,
      ReservationOperationService reservationOperationService,
      ReservationCommandStore commandStore) {
    this.reservationHoldService = reservationHoldService;
    this.reservationOperationService = reservationOperationService;
    this.commandStore = commandStore;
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
