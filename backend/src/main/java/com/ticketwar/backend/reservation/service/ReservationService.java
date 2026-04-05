package com.ticketwar.backend.reservation.service;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.dto.AdminForceReleaseResponseDto;
import com.ticketwar.backend.reservation.dto.HoldSeatRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatResponseDto;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

  private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

  private static final List<ReservationStatus> ACTIVE_HOLD_STATUSES =
      List.of(ReservationStatus.HOLDING, ReservationStatus.PAYMENT_PENDING);

  private final SeatRepository seatRepository;
  private final ReservationRepository reservationRepository;
  private final ReservationProperties reservationProperties;
  private final ReservationPolicyService reservationPolicyService;
  private final SeatEventPublisher seatEventPublisher;

  public ReservationService(
      SeatRepository seatRepository,
      ReservationRepository reservationRepository,
      ReservationProperties reservationProperties,
      ReservationPolicyService reservationPolicyService,
      SeatEventPublisher seatEventPublisher) {
    this.seatRepository = seatRepository;
    this.reservationRepository = reservationRepository;
    this.reservationProperties = reservationProperties;
    this.reservationPolicyService = reservationPolicyService;
    this.seatEventPublisher = seatEventPublisher;
  }

  @Transactional
  public HoldSeatResponseDto hold(Long userId, HoldSeatRequestDto request) {
    Reservation reservation = holdInternal(userId, request.gameId(), request.seatId(), false);
    return toResponse(reservation);
  }

  @Transactional
  public Reservation holdForPayment(Long userId, Long gameId, Long seatId) {
    return holdInternal(userId, gameId, seatId, true);
  }

  @Transactional
  public void releaseHold(Long userId, Long reservationId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    Reservation reservation =
        reservationRepository
            .findByIdForUpdate(reservationId)
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));

    if (!reservation.getUserId().equals(userId)) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_OWNED);
    }

    if (!ACTIVE_HOLD_STATUSES.contains(reservation.getStatus())) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_CANCELLABLE);
    }
    ReservationPolicySnapshot policy =
        reservationPolicyService.resolveForGame(reservation.getGame());
    validateCancellationWindow(reservation, OffsetDateTime.now(), policy);

    Seat seat =
        seatRepository
            .findByIdForUpdate(reservation.getSeat().getId())
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));

    if (seat.getStatus() == SeatStatus.HELD) {
      seat.markAvailable();
    }
    reservation.cancel();

    seatEventPublisher.publish(
        new SeatStatusEvent(
            SeatEventType.SEAT_RELEASED,
            null,
            reservation.getGame().getId(),
            seat.getId(),
            seat.getStatus().name(),
            reservation.getStatus().name(),
            null,
            reservation.getUserId(),
            reservation.getHoldExpiresAt(),
            OffsetDateTime.now()));
  }

  @Transactional
  public AdminForceReleaseResponseDto forceReleaseByAdmin(
      Long adminId, Long reservationId, String reason) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    if (reason == null || reason.isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    Reservation reservation =
        reservationRepository
            .findByIdForUpdate(reservationId)
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));
    if (!ACTIVE_HOLD_STATUSES.contains(reservation.getStatus())) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_CANCELLABLE);
    }

    Seat seat =
        seatRepository
            .findByIdForUpdate(reservation.getSeat().getId())
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));
    if (seat.getStatus() != SeatStatus.HELD) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_CANCELLABLE);
    }

    String normalizedReason = reason.trim();
    if (reservation.getStatus() == ReservationStatus.PAYMENT_PENDING) {
      reservation.fail("ADMIN_FORCE_RELEASE: " + normalizedReason);
    } else {
      reservation.cancel();
    }
    seat.markAvailable();

    OffsetDateTime executedAt = OffsetDateTime.now();
    seatEventPublisher.publish(
        new SeatStatusEvent(
            SeatEventType.SEAT_RELEASED,
            null,
            reservation.getGame().getId(),
            seat.getId(),
            seat.getStatus().name(),
            reservation.getStatus().name(),
            null,
            reservation.getUserId(),
            reservation.getHoldExpiresAt(),
            executedAt));

    log.info(
        "Admin manual force release: adminId={}, reservationId={}, gameId={}, seatId={}, reservationStatus={}, seatStatus={}, reason={}, traceId={}, executedAt={}",
        adminId,
        reservation.getId(),
        reservation.getGame().getId(),
        seat.getId(),
        reservation.getStatus().name(),
        seat.getStatus().name(),
        normalizedReason,
        MDC.get("traceId"),
        executedAt);

    return new AdminForceReleaseResponseDto(
        adminId,
        reservation.getId(),
        reservation.getGame().getId(),
        seat.getId(),
        reservation.getStatus().name(),
        seat.getStatus().name(),
        normalizedReason,
        executedAt);
  }

  @Transactional
  public int expireHolds() {
    OffsetDateTime now = OffsetDateTime.now();
    List<Reservation> expiredReservations =
        reservationRepository.findExpiredReservations(ACTIVE_HOLD_STATUSES, now);

    int expiredCount = 0;
    for (Reservation reservation : expiredReservations) {
      Seat seat =
          seatRepository
              .findByIdForUpdate(reservation.getSeat().getId())
              .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));

      if (seat.getStatus() == SeatStatus.HELD) {
        seat.markAvailable();
      }
      reservation.expire();
      seatEventPublisher.publish(
          new SeatStatusEvent(
              SeatEventType.SEAT_HOLD_EXPIRED,
              null,
              reservation.getGame().getId(),
              seat.getId(),
              seat.getStatus().name(),
              reservation.getStatus().name(),
              null,
              reservation.getUserId(),
              reservation.getHoldExpiresAt(),
              OffsetDateTime.now()));
      expiredCount++;
    }

    return expiredCount;
  }

  private Reservation holdInternal(Long userId, Long gameId, Long seatId, boolean paymentEntry) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    Seat seat =
        seatRepository
            .findByIdForUpdate(seatId)
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));

    if (!seat.getGame().getId().equals(gameId)) {
      throw new BusinessException(ReservationErrorCode.SEAT_GAME_MISMATCH);
    }

    OffsetDateTime now = OffsetDateTime.now();
    ReservationPolicySnapshot policy = reservationPolicyService.resolveForGame(seat.getGame());
    validateBookingWindow(seat.getGame().getStartsAt(), now, policy);
    Optional<Reservation> activeSeatHold =
        reservationRepository.findActiveSeatHolds(seat.getId(), ACTIVE_HOLD_STATUSES, now).stream()
            .findFirst();

    if (activeSeatHold.isPresent()) {
      Reservation reservation = activeSeatHold.get();
      if (!reservation.getUserId().equals(userId)) {
        throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
      }
      if (paymentEntry && reservation.getStatus() == ReservationStatus.HOLDING) {
        reservation.markPaymentPending();
      }
      return reservation;
    }

    long activeHoldCount =
        reservationRepository.countActiveHoldsByUserId(userId, ACTIVE_HOLD_STATUSES, now);
    if (activeHoldCount >= reservationProperties.getMaxHoldPerUser()) {
      throw new BusinessException(ReservationErrorCode.HOLD_LIMIT_EXCEEDED);
    }

    long ticketUsageCount =
        reservationRepository.countTicketUsageByUserAndGame(
            userId, gameId, ACTIVE_HOLD_STATUSES, ReservationStatus.CONFIRMED, now);
    if (ticketUsageCount >= policy.maxTicketsPerUserPerGame()) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_PURCHASE_LIMIT_EXCEEDED);
    }

    if (seat.getStatus() == SeatStatus.BOOKED) {
      throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_BOOKED);
    }

    if (seat.getStatus() != SeatStatus.AVAILABLE) {
      throw new BusinessException(ReservationErrorCode.SEAT_NOT_HOLDABLE);
    }

    OffsetDateTime expiresAt = now.plusSeconds(reservationProperties.getHoldSeconds());
    seat.markHeld();

    Reservation reservation =
        new Reservation(
            userId,
            seat.getGame(),
            seat,
            paymentEntry ? ReservationStatus.PAYMENT_PENDING : ReservationStatus.HOLDING,
            expiresAt);

    Reservation saved = reservationRepository.save(reservation);
    seatEventPublisher.publish(
        new SeatStatusEvent(
            SeatEventType.SEAT_HELD,
            null,
            saved.getGame().getId(),
            saved.getSeat().getId(),
            saved.getSeat().getStatus().name(),
            saved.getStatus().name(),
            null,
            saved.getUserId(),
            saved.getHoldExpiresAt(),
            OffsetDateTime.now()));
    return saved;
  }

  private void validateBookingWindow(
      OffsetDateTime gameStartsAt, OffsetDateTime now, ReservationPolicySnapshot policy) {
    OffsetDateTime openAt = gameStartsAt.minusMinutes(policy.openMinutesBeforeGame());
    OffsetDateTime closeAt = gameStartsAt.minusMinutes(policy.closeMinutesBeforeGame());

    if (now.isBefore(openAt)) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_BOOKING_NOT_OPEN);
    }
    if (!now.isBefore(closeAt)) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_BOOKING_CLOSED);
    }
  }

  private void validateCancellationWindow(
      Reservation reservation, OffsetDateTime now, ReservationPolicySnapshot policy) {
    OffsetDateTime cancellationDeadline =
        reservation
            .getGame()
            .getStartsAt()
            .minusMinutes(policy.cancellationDeadlineMinutesBeforeGame());
    if (!now.isBefore(cancellationDeadline)) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_CANCELLATION_DEADLINE_PASSED);
    }
  }

  private HoldSeatResponseDto toResponse(Reservation reservation) {
    return new HoldSeatResponseDto(
        reservation.getId(),
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        reservation.getSeat().getStatus().name(),
        reservation.getHoldExpiresAt());
  }
}
