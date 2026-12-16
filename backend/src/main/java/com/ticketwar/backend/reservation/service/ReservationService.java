package com.ticketwar.backend.reservation.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.game.service.SeasonSeatProtectionPort;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.service.BookingAccessGrantService;
import com.ticketwar.backend.pricing.service.PricingPolicyService;
import com.ticketwar.backend.pricing.service.PricingQuote;
import com.ticketwar.backend.pricing.service.PromotionCodeService;
import com.ticketwar.backend.pricing.service.PromotionDiscount;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.dto.AdminForceReleaseResponseDto;
import com.ticketwar.backend.reservation.dto.HoldSeatBatchRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatBatchResponseDto;
import com.ticketwar.backend.reservation.dto.HoldSeatRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatResponseDto;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
  private final ReservationBatchHoldLockService reservationBatchHoldLockService;
  private final AdminAuditLogService adminAuditLogService;
  private final PricingPolicyService pricingPolicyService;
  private final PromotionCodeService promotionCodeService;
  private final BookingAccessGrantService bookingAccessGrantService;
  private final OperationalMetricsPort operationalMetricsPort;
  private final Clock clock;
  private final SeasonSeatProtectionPort seasonSeats;

  public ReservationService(
      SeatRepository seatRepository,
      ReservationRepository reservationRepository,
      UserRepository userRepository,
      ReservationProperties reservationProperties,
      ReservationPolicyService reservationPolicyService,
      SeatEventPublisher seatEventPublisher,
      ReservationBatchHoldLockService reservationBatchHoldLockService,
      AdminAuditLogService adminAuditLogService,
      PricingPolicyService pricingPolicyService,
      PromotionCodeService promotionCodeService,
      BookingAccessGrantService bookingAccessGrantService,
      OperationalMetricsPort operationalMetricsPort,
      Clock clock,
      SeasonSeatProtectionPort seasonSeats) {
    this.seatRepository = seatRepository;
    this.reservationRepository = reservationRepository;
    this.userRepository = userRepository;
    this.reservationProperties = reservationProperties;
    this.reservationPolicyService = reservationPolicyService;
    this.seatEventPublisher = seatEventPublisher;
    this.reservationBatchHoldLockService = reservationBatchHoldLockService;
    this.adminAuditLogService = adminAuditLogService;
    this.pricingPolicyService = pricingPolicyService;
    this.promotionCodeService = promotionCodeService;
    this.bookingAccessGrantService = bookingAccessGrantService;
    this.operationalMetricsPort = operationalMetricsPort;
    this.clock = clock;
    this.seasonSeats = seasonSeats;
  }

  @Transactional
  public HoldSeatResponseDto hold(Long userId, HoldSeatRequestDto request) {
    try {
      Reservation reservation =
          holdInternal(
              userId,
              request.gameId(),
              request.seatId(),
              false,
              null,
              request.ticketType(),
              request.promotionCode(),
              request.deliveryMethod());
      operationalMetricsPort.holdSucceeded();
      return toResponse(reservation);
    } catch (RuntimeException exception) {
      operationalMetricsPort.holdFailed();
      throw exception;
    }
  }

  @Transactional
  public Reservation holdForPayment(Long userId, Long gameId, Long seatId) {
    return holdForPayment(userId, gameId, seatId, null);
  }

  @Transactional
  public Reservation holdForPayment(
      Long userId, Long gameId, Long seatId, Integer expectedPriceSnapshot) {
    return holdForPayment(userId, gameId, seatId, expectedPriceSnapshot, null, null, null);
  }

  @Transactional
  public Reservation holdForPayment(
      Long userId,
      Long gameId,
      Long seatId,
      Integer expectedPriceSnapshot,
      TicketType ticketType,
      String promotionCode,
      TicketDeliveryMethod deliveryMethod) {
    return holdInternal(
        userId,
        gameId,
        seatId,
        true,
        expectedPriceSnapshot,
        ticketType,
        promotionCode,
        deliveryMethod);
  }

  @Transactional(readOnly = true)
  public Reservation getOwnedReservation(Long userId, Long reservationId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    Reservation reservation =
        reservationRepository
            .findByIdWithGameAndSeat(reservationId)
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.RESERVATION_NOT_FOUND));
    if (!reservation.getUserId().equals(userId)) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_NOT_OWNED);
    }
    return reservation;
  }

  @Transactional
  public HoldSeatBatchResponseDto holdBatch(Long userId, HoldSeatBatchRequestDto request) {
    try {
      HoldSeatBatchResponseDto response = holdBatchInternal(userId, request);
      operationalMetricsPort.holdSucceeded();
      return response;
    } catch (RuntimeException exception) {
      operationalMetricsPort.holdFailed();
      throw exception;
    }
  }

  private HoldSeatBatchResponseDto holdBatchInternal(Long userId, HoldSeatBatchRequestDto request) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    List<Long> seatIds = normalizeBatchSeatIds(request.seatIds());
    if (seatIds.size() > reservationProperties.getMaxHoldPerUser()) {
      throw new BusinessException(ReservationErrorCode.HOLD_LIMIT_EXCEEDED);
    }
    CommercialReservationOptions commercialOptions =
        resolveCommercialOptions(
            request.ticketType(), request.promotionCode(), request.deliveryMethod());

    ReservationBatchHoldLockHandle lockHandle =
        reservationBatchHoldLockService.acquireAllOrThrow(request.gameId(), seatIds);
    registerBatchHoldLockRelease(lockHandle);

    userRepository
        .findByIdForUpdate(userId)
        .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHORIZED));

    List<Seat> lockedSeats = lockSeatsForBatchHold(seatIds);
    validateBatchSeatGameMatch(request.gameId(), lockedSeats);
    if (!seasonSeats.syncAndFindOwners(lockedSeats).isEmpty())
      throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);

    OffsetDateTime now = now();
    Seat firstSeat = lockedSeats.getFirst();
    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, firstSeat.getGame(), now);
    ReservationPolicySnapshot policy = reservationPolicyService.resolveForGame(firstSeat.getGame());
    validateBookingWindow(firstSeat.getGame().getStartsAt(), now, policy, audienceType);

    Map<Long, Reservation> reservationBySeatId = new HashMap<>();
    List<Seat> seatsToCreateReservation = new ArrayList<>();

    for (Seat seat : lockedSeats) {
      Optional<Reservation> activeSeatHold =
          reservationRepository
              .findActiveSeatHolds(seat.getId(), ACTIVE_HOLD_STATUSES, now)
              .stream()
              .findFirst();
      if (activeSeatHold.isPresent()) {
        Reservation existingReservation = activeSeatHold.get();
        if (!existingReservation.getUserId().equals(userId)) {
          throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
        }
        reservationBySeatId.put(seat.getId(), existingReservation);
        continue;
      }

      if (seat.getStatus() == SeatStatus.BOOKED) {
        throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_BOOKED);
      }
      if (seat.getStatus() != SeatStatus.AVAILABLE) {
        throw new BusinessException(ReservationErrorCode.SEAT_NOT_HOLDABLE);
      }

      seatsToCreateReservation.add(seat);
    }

    long activeHoldCount =
        reservationRepository.countActiveHoldsByUserId(userId, ACTIVE_HOLD_STATUSES, now);
    if (activeHoldCount + seatsToCreateReservation.size()
        > reservationProperties.getMaxHoldPerUser()) {
      throw new BusinessException(ReservationErrorCode.HOLD_LIMIT_EXCEEDED);
    }

    long ticketUsageCount =
        reservationRepository.countTicketUsageByUserAndGame(
            userId, request.gameId(), ACTIVE_HOLD_STATUSES, ReservationStatus.CONFIRMED, now);
    if (ticketUsageCount + seatsToCreateReservation.size() > policy.maxTicketsPerUserPerGame()) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_PURCHASE_LIMIT_EXCEEDED);
    }

    OffsetDateTime expiresAt = now.plusSeconds(reservationProperties.getHoldSeconds());
    OffsetDateTime eventOccurredAt = now();
    boolean promotionAppliedInBatch = false;
    for (Seat seat : seatsToCreateReservation) {
      seat.markHeld();
      ReservationPricingSnapshot pricingSnapshot =
          resolvePricingSnapshot(
              userId,
              seat,
              BookingChannel.ONLINE,
              commercialOptions.ticketType(),
              promotionAppliedInBatch ? null : commercialOptions.promotionCode(),
              now);
      if (pricingSnapshot.promotionDiscount().code() != null) {
        promotionAppliedInBatch = true;
      }
      Reservation reservation =
          saveHoldReservation(
              new Reservation(
                  userId,
                  seat.getGame(),
                  seat,
                  ReservationStatus.HOLDING,
                  expiresAt,
                  BookingChannel.ONLINE,
                  audienceType,
                  pricingSnapshot.pricingQuote(),
                  pricingSnapshot.promotionDiscount().code(),
                  pricingSnapshot.promotionDiscount().discountAmount(),
                  commercialOptions.deliveryMethod()));
      reservationBySeatId.put(seat.getId(), reservation);
      publishSeatHeldEvent(reservation, eventOccurredAt);
    }

    List<HoldSeatResponseDto> holds =
        seatIds.stream().map(seatId -> toResponse(reservationBySeatId.get(seatId))).toList();
    return new HoldSeatBatchResponseDto(request.gameId(), holds);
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
    validateCancellationWindow(reservation, now(), policy);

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
            now()));
  }

  @Transactional
  public AdminForceReleaseResponseDto forceReleaseByAdmin(
      Long adminId, Long reservationId, String reason) {
    return forceReleaseByAdmin(adminId, "OPS_ADMIN", reservationId, reason);
  }

  @Transactional
  public AdminForceReleaseResponseDto forceReleaseByAdmin(
      Long adminId, String actorRole, Long reservationId, String reason) {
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

    OffsetDateTime executedAt = now();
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
    adminAuditLogService.record(
        adminId,
        actorRole == null ? "OPS_ADMIN" : actorRole,
        "ADMIN_RESERVATION_FORCE_RELEASE",
        "RESERVATION",
        String.valueOf(reservation.getId()),
        normalizedReason,
        reservation.getBookingChannel().name(),
        "GAME",
        String.valueOf(reservation.getGame().getId()));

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
    OffsetDateTime now = now();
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
    return holdInternal(userId, gameId, seatId, paymentEntry, null, null, null, null);
  }

  private Reservation holdInternal(
      Long userId,
      Long gameId,
      Long seatId,
      boolean paymentEntry,
      Integer expectedPriceSnapshot,
      TicketType ticketType,
      String promotionCode,
      TicketDeliveryMethod deliveryMethod) {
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
    if (!seasonSeats.syncAndFindOwners(List.of(seat)).isEmpty())
      throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);

    OffsetDateTime now = now();
    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, seat.getGame(), now);
    ReservationPolicySnapshot policy = reservationPolicyService.resolveForGame(seat.getGame());
    validateBookingWindow(seat.getGame().getStartsAt(), now, policy, audienceType);
    CommercialReservationOptions commercialOptions =
        resolveCommercialOptions(ticketType, promotionCode, deliveryMethod);
    Optional<Reservation> activeSeatHold =
        reservationRepository.findActiveSeatHolds(seat.getId(), ACTIVE_HOLD_STATUSES, now).stream()
            .findFirst();

    if (activeSeatHold.isPresent()) {
      Reservation reservation = activeSeatHold.get();
      if (!reservation.getUserId().equals(userId)) {
        throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
      }
      validateExpectedPriceSnapshot(expectedPriceSnapshot, reservation.getPriceSnapshot());
      if (paymentEntry && reservation.getStatus() == ReservationStatus.HOLDING) {
        ReservationPricingSnapshot pricingSnapshot =
            resolvePricingSnapshot(
                userId,
                seat,
                BookingChannel.ONLINE,
                commercialOptions.ticketType(),
                commercialOptions.promotionCode(),
                now);
        reservation.updateCommercialOptions(
            pricingSnapshot.pricingQuote(),
            pricingSnapshot.promotionDiscount().code(),
            pricingSnapshot.promotionDiscount().discountAmount(),
            commercialOptions.deliveryMethod());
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
    ReservationPricingSnapshot pricingSnapshot =
        resolvePricingSnapshot(
            userId,
            seat,
            BookingChannel.ONLINE,
            commercialOptions.ticketType(),
            commercialOptions.promotionCode(),
            now);
    validateExpectedPriceSnapshot(
        expectedPriceSnapshot, pricingSnapshot.pricingQuote().finalPrice());
    seat.markHeld();

    Reservation reservation =
        new Reservation(
            userId,
            seat.getGame(),
            seat,
            paymentEntry ? ReservationStatus.PAYMENT_PENDING : ReservationStatus.HOLDING,
            expiresAt,
            BookingChannel.ONLINE,
            audienceType,
            pricingSnapshot.pricingQuote(),
            pricingSnapshot.promotionDiscount().code(),
            pricingSnapshot.promotionDiscount().discountAmount(),
            commercialOptions.deliveryMethod());

    Reservation saved = saveHoldReservation(reservation);
    publishSeatHeldEvent(saved, now());
    return saved;
  }

  private void validateExpectedPriceSnapshot(Integer expectedPriceSnapshot, Integer priceSnapshot) {
    if (expectedPriceSnapshot != null && !expectedPriceSnapshot.equals(priceSnapshot)) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_PRICE_CHANGED);
    }
  }

  private OffsetDateTime resolveCheckoutExpiresAt(OffsetDateTime now) {
    long checkoutGraceSeconds = Math.max(1, reservationProperties.getCheckoutGraceSeconds());
    return now.plusSeconds(checkoutGraceSeconds);
  }

  private CommercialReservationOptions resolveCommercialOptions(
      TicketType ticketType, String promotionCode, TicketDeliveryMethod deliveryMethod) {
    TicketType resolvedTicketType = ticketType == null ? TicketType.ADULT : ticketType;
    TicketDeliveryMethod resolvedDeliveryMethod =
        deliveryMethod == null ? TicketDeliveryMethod.MOBILE_QR : deliveryMethod;
    if (resolvedDeliveryMethod == TicketDeliveryMethod.BOX_OFFICE_PAPER) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return new CommercialReservationOptions(
        resolvedTicketType,
        promotionCodeService.normalizeCode(promotionCode),
        resolvedDeliveryMethod);
  }

  private ReservationPricingSnapshot resolvePricingSnapshot(
      Long userId,
      Seat seat,
      BookingChannel bookingChannel,
      TicketType ticketType,
      String promotionCode,
      OffsetDateTime now) {
    PricingQuote baseQuote =
        pricingPolicyService.quote(seat.getGame(), seat, bookingChannel, ticketType);
    PromotionDiscount promotionDiscount =
        promotionCodeService.quotePromotion(
            userId,
            seat.getGame(),
            seat,
            bookingChannel,
            ticketType,
            baseQuote.finalPrice(),
            promotionCode,
            now);
    if (promotionDiscount.discountAmount() <= 0) {
      return new ReservationPricingSnapshot(baseQuote, promotionDiscount);
    }
    int totalDiscount = baseQuote.discountAmount() + promotionDiscount.discountAmount();
    int finalPrice = Math.max(0, baseQuote.finalPrice() - promotionDiscount.discountAmount());
    PricingQuote adjustedQuote =
        new PricingQuote(
            baseQuote.basePrice(),
            totalDiscount,
            finalPrice,
            baseQuote.ticketType(),
            baseQuote.discountType(),
            baseQuote.policyName(),
            baseQuote.policyId());
    return new ReservationPricingSnapshot(adjustedQuote, promotionDiscount);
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
            now()));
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
      OffsetDateTime gameStartsAt,
      OffsetDateTime now,
      ReservationPolicySnapshot policy,
      BookingAudienceType audienceType) {
    OffsetDateTime openAt =
        BaseballBookingSchedule.generalOpenAt(gameStartsAt, policy.openMinutesBeforeGame());
    OffsetDateTime closeAt = gameStartsAt.minusMinutes(policy.closeMinutesBeforeGame());

    boolean hasPriorityAccess = audienceType != null && audienceType != BookingAudienceType.GENERAL;
    if (hasPriorityAccess) openAt = openAt.minusHours(1);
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
    TicketDeliveryMethod deliveryMethod = reservation.getDeliveryMethod();
    return new HoldSeatResponseDto(
        reservation.getId(),
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        reservation.getSeat().getStatus().name(),
        reservation.getHoldExpiresAt(),
        reservation.getPriceSnapshot(),
        reservation.getBasePriceSnapshot(),
        reservation.getDiscountAmountSnapshot(),
        reservation.getTicketType().name(),
        reservation.getPricingPolicyName(),
        reservation.getPromotionCode(),
        reservation.getPromotionDiscountAmountSnapshot(),
        deliveryMethod.name(),
        deliveryMethod.getLabel(),
        deliveryMethod.getGuide());
  }

  private List<Long> normalizeBatchSeatIds(List<Long> seatIds) {
    if (seatIds == null || seatIds.isEmpty()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    boolean hasInvalidSeatId = seatIds.stream().anyMatch(seatId -> seatId == null || seatId <= 0);
    if (hasInvalidSeatId) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    long uniqueCount = seatIds.stream().distinct().count();
    if (uniqueCount != seatIds.size()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return List.copyOf(seatIds);
  }

  private List<Seat> lockSeatsForBatchHold(List<Long> seatIds) {
    List<Long> sortedSeatIds = seatIds.stream().sorted().toList();
    List<Seat> seats = new ArrayList<>(sortedSeatIds.size());
    for (Long seatId : sortedSeatIds) {
      Seat seat =
          seatRepository
              .findByIdForUpdate(seatId)
              .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));
      seats.add(seat);
    }
    return seats;
  }

  private void validateBatchSeatGameMatch(Long gameId, List<Seat> seats) {
    boolean hasDifferentGame =
        seats.stream().anyMatch(seat -> !seat.getGame().getId().equals(gameId));
    if (hasDifferentGame) {
      throw new BusinessException(ReservationErrorCode.SEAT_GAME_MISMATCH);
    }
  }

  private Reservation saveHoldReservation(Reservation reservation) {
    try {
      return reservationRepository.save(reservation);
    } catch (DataIntegrityViolationException exception) {
      if (isActiveSeatReservationConflict(exception)) {
        throw new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD);
      }
      throw exception;
    }
  }

  private void publishSeatHeldEvent(Reservation reservation, OffsetDateTime occurredAt) {
    seatEventPublisher.publish(
        new SeatStatusEvent(
            SeatEventType.SEAT_HELD,
            null,
            reservation.getGame().getId(),
            reservation.getSeat().getId(),
            reservation.getSeat().getStatus().name(),
            reservation.getStatus().name(),
            null,
            reservation.getUserId(),
            reservation.getHoldExpiresAt(),
            occurredAt));
  }

  private void registerBatchHoldLockRelease(ReservationBatchHoldLockHandle lockHandle) {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
              reservationBatchHoldLockService.release(lockHandle);
            }
          });
      return;
    }
    reservationBatchHoldLockService.release(lockHandle);
  }

  private record CommercialReservationOptions(
      TicketType ticketType, String promotionCode, TicketDeliveryMethod deliveryMethod) {}

  private record ReservationPricingSnapshot(
      PricingQuote pricingQuote, PromotionDiscount promotionDiscount) {}

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
