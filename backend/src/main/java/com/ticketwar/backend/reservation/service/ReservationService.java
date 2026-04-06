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
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

  private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

  private static final List<ReservationStatus> ACTIVE_HOLD_STATUSES =
      List.of(ReservationStatus.HOLDING, ReservationStatus.PAYMENT_PENDING);

  private final SeatRepository seatRepository;
  private final ReservationRepository reservationRepository;
  private final UserRepository userRepository;
  private final ReservationProperties reservationProperties;
  private final ReservationPolicyService reservationPolicyService;
  private final SeatEventPublisher seatEventPublisher;

  public ReservationService(
      SeatRepository seatRepository,
      ReservationRepository reservationRepository,
      UserRepository userRepository,
      ReservationProperties reservationProperties,
      ReservationPolicyService reservationPolicyService,
      SeatEventPublisher seatEventPublisher) {
    this.seatRepository = seatRepository;
    this.reservationRepository = reservationRepository;
    this.userRepository = userRepository;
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

    Seat seat = lockSeatForReservation(reservationId);
    Reservation reservation = lockReservationForUpdate(reservationId);

    if (!reservation.getUserId().equals(userId)) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_OWNED);
    }

    if (!ACTIVE_HOLD_STATUSES.contains(reservation.getStatus())) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_CANCELLABLE);
    }
    ReservationPolicySnapshot policy =
        reservationPolicyService.resolveForGame(reservation.getGame());
    validateCancellationWindow(reservation, OffsetDateTime.now(), policy);

    OffsetDateTime holdExpiresAt = reservation.getHoldExpiresAt();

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
            holdExpiresAt,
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

    Seat seat = lockSeatForReservation(reservationId);
    Reservation reservation = lockReservationForUpdate(reservationId);
    if (!ACTIVE_HOLD_STATUSES.contains(reservation.getStatus())) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_CANCELLABLE);
    }
    if (seat.getStatus() != SeatStatus.HELD) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_CANCELLABLE);
    }

    OffsetDateTime holdExpiresAt = reservation.getHoldExpiresAt();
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
            holdExpiresAt,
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
    int batchSize = Math.max(1, reservationProperties.getExpireBatchSize());
    List<Long> expiredReservationIds =
        reservationRepository.findExpiredReservationIds(
            ACTIVE_HOLD_STATUSES, now, PageRequest.of(0, batchSize));

    int expiredCount = 0;
    for (Long reservationId : expiredReservationIds) {
      if (expireSingleHold(reservationId, now)) {
        expiredCount++;
      }
    }

    return expiredCount;
  }

  private Reservation holdInternal(Long userId, Long gameId, Long seatId, boolean paymentEntry) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    userRepository
        .findByIdForUpdate(userId)
        .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHORIZED));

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
        reservation.markPaymentPending(resolveCheckoutExpiresAt(now));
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

    OffsetDateTime expiresAt =
        paymentEntry
            ? resolveCheckoutExpiresAt(now)
            : now.plusSeconds(reservationProperties.getHoldSeconds());
    seat.markHeld();

    Reservation reservation =
        new Reservation(
            userId,
            seat.getGame(),
            seat,
            paymentEntry ? ReservationStatus.PAYMENT_PENDING : ReservationStatus.HOLDING,
            expiresAt);

    Reservation saved;
    try {
      saved = reservationRepository.save(reservation);
    } catch (DataIntegrityViolationException exception) {
      if (isActiveSeatReservationConflict(exception)) {
        throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
      }
      throw exception;
    }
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

  private OffsetDateTime resolveCheckoutExpiresAt(OffsetDateTime now) {
    long checkoutGraceSeconds = Math.max(1, reservationProperties.getCheckoutGraceSeconds());
    return now.plusSeconds(checkoutGraceSeconds);
  }

  private boolean expireSingleHold(Long reservationId, OffsetDateTime now) {
    Seat seat = lockSeatForReservation(reservationId);
    Reservation reservation = lockReservationForUpdate(reservationId);

    if (!ACTIVE_HOLD_STATUSES.contains(reservation.getStatus())) {
      return false;
    }
    if (reservation.getHoldExpiresAt() == null || reservation.getHoldExpiresAt().isAfter(now)) {
      return false;
    }

    OffsetDateTime holdExpiresAt = reservation.getHoldExpiresAt();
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
            holdExpiresAt,
            OffsetDateTime.now()));
    return true;
  }

  private Seat lockSeatForReservation(Long reservationId) {
    Long seatId =
        reservationRepository
            .findSeatIdByReservationId(reservationId)
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));

    return seatRepository
        .findByIdForUpdate(seatId)
        .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));
  }

  private Reservation lockReservationForUpdate(Long reservationId) {
    return reservationRepository
        .findByIdForUpdate(reservationId)
        .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));
  }

  private boolean isActiveSeatReservationConflict(Throwable throwable) {
    Throwable current = throwable;
    while (current != null) {
      String message = current.getMessage();
      if (message != null) {
        String lower = message.toLowerCase();
        if (lower.contains("uq_reservations_active_or_confirmed_per_seat")
            || (lower.contains("reservations")
                && lower.contains("seat")
                && (lower.contains("duplicate key") || lower.contains("unique constraint")))) {
          return true;
        }
      }
      current = current.getCause();
    }
    return false;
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
