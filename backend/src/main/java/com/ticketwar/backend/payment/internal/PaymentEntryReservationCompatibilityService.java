package com.ticketwar.backend.payment.internal;

import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationBatchPrepareRequest;
import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationBatchPrepareResponse;
import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationPrepareItem;
import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationPrepareRequest;
import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationPrepareResponse;
import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationReleaseRequest;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.reporting.entity.SettlementStatus;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.reservation.service.ReservationService;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentEntryReservationCompatibilityService {

  private final ReservationService reservationService;
  private final ReservationPolicyService reservationPolicyService;
  private final GameSettlementRepository gameSettlementRepository;

  public PaymentEntryReservationCompatibilityService(
      ReservationService reservationService,
      ReservationPolicyService reservationPolicyService,
      GameSettlementRepository gameSettlementRepository) {
    this.reservationService = reservationService;
    this.reservationPolicyService = reservationPolicyService;
    this.gameSettlementRepository = gameSettlementRepository;
  }

  @Transactional
  public ReservationPrepareResponse prepare(ReservationPrepareRequest request) {
    Reservation reservation =
        reservationService.holdForPayment(
            request.userId(),
            request.gameId(),
            request.seatId(),
            request.expectedAmount(),
            ticketType(request.ticketType()),
            request.promotionCode(),
            deliveryMethod(request.deliveryMethod()));
    return toResponse(reservation);
  }

  @Transactional
  public ReservationBatchPrepareResponse prepareBatch(ReservationBatchPrepareRequest request) {
    HashSet<Long> seatIds = new HashSet<>();
    for (ReservationPrepareItem item : request.items()) {
      if (!seatIds.add(item.seatId())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Duplicate seatId is not allowed.");
      }
    }
    List<ReservationPrepareResponse> reservations =
        request.items().stream()
            .map(
                item ->
                    prepare(
                        new ReservationPrepareRequest(
                            request.userId(),
                            request.gameId(),
                            item.seatId(),
                            item.expectedAmount(),
                            item.ticketType(),
                            item.promotionCode(),
                            item.deliveryMethod())))
            .toList();
    return new ReservationBatchPrepareResponse(reservations);
  }

  @Transactional(readOnly = true)
  public ReservationPrepareResponse get(Long userId, Long reservationId) {
    Reservation reservation = reservationService.getOwnedReservation(userId, reservationId);
    return toResponse(reservation);
  }

  @Transactional
  public void release(ReservationReleaseRequest request) {
    for (Long reservationId : request.reservationIds()) {
      reservationService.releaseHold(request.userId(), reservationId);
    }
  }

  private ReservationPrepareResponse toResponse(Reservation reservation) {
    ReservationPolicySnapshot policy =
        reservationPolicyService.resolveForGame(reservation.getGame());
    OffsetDateTime refundableUntil =
        reservation
            .getGame()
            .getStartsAt()
            .minusMinutes(policy.cancellationDeadlineMinutesBeforeGame());
    boolean settlementClosed =
        gameSettlementRepository
            .findByGameId(reservation.getGame().getId())
            .filter(settlement -> settlement.getStatus() == SettlementStatus.CLOSED)
            .isPresent();
    return new ReservationPrepareResponse(
        reservation.getId(),
        reservation.getUserId(),
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        reservation.getPriceSnapshot(),
        reservation.getStatus().name(),
        reservation.getSeat().getStatus().name(),
        reservation.getHoldExpiresAt(),
        reservation.getBookingChannel().name(),
        reservation.getBookingAudienceType().name(),
        reservation.getTicketType().name(),
        reservation.getDeliveryMethod().name(),
        refundableUntil,
        settlementClosed);
  }

  private TicketType ticketType(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return TicketType.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported ticketType.");
    }
  }

  private TicketDeliveryMethod deliveryMethod(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return TicketDeliveryMethod.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported deliveryMethod.");
    }
  }
}
