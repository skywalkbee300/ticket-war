package com.ticketwar.backend.resale.service;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.pricing.service.BookingAccessGrantService;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import com.ticketwar.backend.resale.config.ResaleProperties;
import com.ticketwar.backend.resale.dto.ResaleOfferResponseDto;
import com.ticketwar.backend.resale.dto.ResaleWaitlistItemResponseDto;
import com.ticketwar.backend.resale.dto.ResaleWaitlistListResponseDto;
import com.ticketwar.backend.resale.dto.ResaleWaitlistRegisterRequestDto;
import com.ticketwar.backend.resale.entity.ResaleOffer;
import com.ticketwar.backend.resale.entity.ResaleOfferStatus;
import com.ticketwar.backend.resale.entity.ResaleWaitlistEntry;
import com.ticketwar.backend.resale.entity.ResaleWaitlistStatus;
import com.ticketwar.backend.resale.exception.ResaleErrorCode;
import com.ticketwar.backend.resale.repository.ResaleOfferRepository;
import com.ticketwar.backend.resale.repository.ResaleWaitlistEntryRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResaleService {

  private static final List<ResaleWaitlistStatus> ACTIVE_WAITLIST_STATUSES =
      List.of(ResaleWaitlistStatus.WAITING, ResaleWaitlistStatus.OFFERED);
  private static final List<ReservationStatus> ACTIVE_PURCHASE_STATUSES =
      List.of(ReservationStatus.HOLDING, ReservationStatus.PAYMENT_PENDING);

  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final ReservationRepository reservationRepository;
  private final ReservationPolicyService reservationPolicyService;
  private final BookingAccessGrantService bookingAccessGrantService;
  private final ResaleWaitlistEntryRepository waitlistEntryRepository;
  private final ResaleOfferRepository resaleOfferRepository;
  private final ResaleProperties resaleProperties;
  private final NotificationRequestPort notificationRequestPort;
  private final SeatEventPublisher seatEventPublisher;
  private final Clock clock;

  public ResaleService(
      GameRepository gameRepository,
      SeatRepository seatRepository,
      ReservationRepository reservationRepository,
      ReservationPolicyService reservationPolicyService,
      BookingAccessGrantService bookingAccessGrantService,
      ResaleWaitlistEntryRepository waitlistEntryRepository,
      ResaleOfferRepository resaleOfferRepository,
      ResaleProperties resaleProperties,
      NotificationRequestPort notificationRequestPort,
      SeatEventPublisher seatEventPublisher,
      Clock clock) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.reservationRepository = reservationRepository;
    this.reservationPolicyService = reservationPolicyService;
    this.bookingAccessGrantService = bookingAccessGrantService;
    this.waitlistEntryRepository = waitlistEntryRepository;
    this.resaleOfferRepository = resaleOfferRepository;
    this.resaleProperties = resaleProperties;
    this.notificationRequestPort = notificationRequestPort;
    this.seatEventPublisher = seatEventPublisher;
    this.clock = clock;
  }

  @Transactional
  public ResaleWaitlistItemResponseDto register(
      Long userId, ResaleWaitlistRegisterRequestDto request) {
    validateUserId(userId);
    Game game =
        gameRepository
            .findById(request.gameId())
            .orElseThrow(() -> new BusinessException(GameErrorCode.GAME_NOT_FOUND));
    Seat seat = null;
    if (request.seatId() != null) {
      seat =
          seatRepository
              .findById(request.seatId())
              .orElseThrow(() -> new BusinessException(GameErrorCode.SEAT_NOT_FOUND));
      if (!seat.getGame().getId().equals(game.getId())) {
        throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
      }
    }

    if (waitlistEntryRepository.existsActiveByUserAndScope(
        userId, game.getId(), request.seatId(), ACTIVE_WAITLIST_STATUSES)) {
      throw new BusinessException(ResaleErrorCode.RESALE_WAITLIST_ALREADY_EXISTS);
    }

    OffsetDateTime now = now();
    ResaleWaitlistEntry saved =
        waitlistEntryRepository.save(
            new ResaleWaitlistEntry(
                userId,
                game,
                seat,
                seat == null ? request.preferredSection() : null,
                seat == null ? request.preferredGrade() : null,
                resolvePriorityScore(userId, game, now)));
    return toWaitlistItem(saved, null);
  }

  @Transactional(readOnly = true)
  public ResaleWaitlistListResponseDto getMyWaitlist(Long userId) {
    validateUserId(userId);
    List<ResaleWaitlistEntry> entries = waitlistEntryRepository.findMyEntries(userId);
    if (entries.isEmpty()) {
      return new ResaleWaitlistListResponseDto(List.of());
    }
    Map<Long, ResaleOffer> offerByEntryId =
        resaleOfferRepository.findByWaitlistEntryIds(toEntryIds(entries)).stream()
            .collect(
                Collectors.toMap(
                    offer -> offer.getWaitlistEntry().getId(),
                    Function.identity(),
                    (left, right) -> left.getId() > right.getId() ? left : right));
    return new ResaleWaitlistListResponseDto(
        entries.stream()
            .map(entry -> toWaitlistItem(entry, offerByEntryId.get(entry.getId())))
            .toList());
  }

  @Transactional
  public ResaleWaitlistItemResponseDto cancelWaitlist(Long userId, Long entryId) {
    validateUserId(userId);
    ResaleWaitlistEntry entry =
        waitlistEntryRepository
            .findByIdForUpdate(entryId)
            .orElseThrow(() -> new BusinessException(ResaleErrorCode.RESALE_WAITLIST_NOT_FOUND));
    validateWaitlistOwner(userId, entry);

    if (entry.isWaiting()) {
      entry.cancel(now());
      return toWaitlistItem(entry, null);
    }
    if (!entry.isOffered()) {
      throw new BusinessException(ResaleErrorCode.RESALE_WAITLIST_NOT_CANCELLABLE);
    }

    ResaleOffer offer = findLatestOffer(entry);
    OffsetDateTime now = now();
    offer.cancel(now);
    entry.cancel(now);
    reassignOrReleaseSeat(offer.getSeat(), now);
    return toWaitlistItem(entry, offer);
  }

  @Transactional
  public ResaleOfferResponseDto declineOffer(Long userId, Long offerId) {
    ResaleOffer offer = findOwnedOfferForUpdate(userId, offerId);
    if (!offer.isOffered()) {
      throw new BusinessException(ResaleErrorCode.RESALE_OFFER_INVALID_STATE);
    }

    OffsetDateTime now = now();
    if (offer.isExpired(now)) {
      expireOffer(offer, now);
      reassignOrReleaseSeat(offer.getSeat(), now);
      return toOfferResponse(offer);
    }

    offer.decline(now);
    offer.getWaitlistEntry().cancel(now);
    notificationRequestPort.notifyResaleOfferDeclined(offer);
    reassignOrReleaseSeat(offer.getSeat(), now);
    return toOfferResponse(offer);
  }

  @Transactional
  public Reservation acceptOfferForPayment(
      Long userId, Long offerId, OffsetDateTime checkoutExpiresAt) {
    ResaleOffer offer = findOwnedOfferForUpdate(userId, offerId);
    OffsetDateTime now = now();
    if (!offer.isOffered()) {
      throw new BusinessException(ResaleErrorCode.RESALE_OFFER_INVALID_STATE);
    }
    if (offer.isExpired(now)) {
      throw new BusinessException(ResaleErrorCode.RESALE_OFFER_EXPIRED);
    }
    validatePurchaseLimit(userId, offer.getGame(), now);

    Seat seat =
        seatRepository
            .findByIdForUpdate(offer.getSeat().getId())
            .orElseThrow(() -> new BusinessException(ResaleErrorCode.RESALE_SEAT_NOT_AVAILABLE));
    if (seat.getStatus() != SeatStatus.ADMIN_HELD) {
      throw new BusinessException(ResaleErrorCode.RESALE_SEAT_NOT_AVAILABLE);
    }

    seat.markHeld();
    Reservation reservation =
        reservationRepository.save(
            new Reservation(
                userId,
                seat.getGame(),
                seat,
                ReservationStatus.PAYMENT_PENDING,
                checkoutExpiresAt,
                BookingChannel.RESALE,
                seat.getPrice()));
    offer.accept(reservation, now);
    offer.getWaitlistEntry().markFulfilled(now);
    notificationRequestPort.notifyResaleOfferAccepted(offer);
    publishSeatEvent(SeatEventType.SEAT_HELD, seat, reservation, userId, checkoutExpiresAt, now);
    return reservation;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void expireOfferForAcceptanceAttempt(Long userId, Long offerId) {
    ResaleOffer offer = findOwnedOfferForUpdate(userId, offerId);
    OffsetDateTime now = now();
    if (!offer.isExpired(now)) {
      return;
    }
    expireOffer(offer, now);
    reassignOrReleaseSeat(offer.getSeat(), now);
  }

  @Transactional
  public boolean issueOfferForReleasedSeat(Seat seat) {
    return issueOfferForReleasedSeat(seat, now()).isPresent();
  }

  @Transactional
  public boolean releaseAcceptedOfferForPaymentAbandonment(Reservation reservation) {
    if (reservation == null || reservation.getBookingChannel() != BookingChannel.RESALE) {
      return false;
    }
    ResaleOffer offer =
        resaleOfferRepository
            .findAcceptedByReservationIdForUpdate(reservation.getId())
            .orElse(null);
    if (offer == null) {
      return false;
    }
    OffsetDateTime now = now();
    offer.cancel(now);
    if (offer
        .getWaitlistEntry()
        .canRetryPayment(resaleProperties.getAcceptedOfferPaymentRetryLimit())) {
      offer.getWaitlistEntry().reopenForPaymentRetry();
    } else {
      offer.getWaitlistEntry().cancel(now);
    }
    return issueOfferForReleasedSeat(reservation.getSeat(), now).isPresent();
  }

  @Transactional
  public int expireOffers() {
    OffsetDateTime now = now();
    List<Long> expiredOfferIds =
        resaleOfferRepository.findExpiredOfferIds(
            ResaleOfferStatus.OFFERED,
            now,
            PageRequest.of(0, Math.max(1, resaleProperties.getOfferExpireBatchSize())));

    int expiredCount = 0;
    for (Long offerId : expiredOfferIds) {
      if (expireSingleOffer(offerId, now)) {
        expiredCount++;
      }
    }
    return expiredCount;
  }

  private boolean expireSingleOffer(Long offerId, OffsetDateTime now) {
    ResaleOffer offer = resaleOfferRepository.findByIdForUpdate(offerId).orElse(null);
    if (offer == null || !offer.isExpired(now)) {
      return false;
    }
    expireOffer(offer, now);
    reassignOrReleaseSeat(offer.getSeat(), now);
    return true;
  }

  private void expireOffer(ResaleOffer offer, OffsetDateTime now) {
    offer.expire(now);
    offer.getWaitlistEntry().expire(now);
    notificationRequestPort.notifyResaleOfferExpired(offer);
  }

  private Optional<ResaleOffer> issueOfferForReleasedSeat(Seat seat, OffsetDateTime now) {
    List<ResaleWaitlistEntry> nextEntries =
        waitlistEntryRepository.findNextWaitingForSeat(
            seat.getGame().getId(),
            seat.getId(),
            seat.getSection(),
            seat.getGrade(),
            PageRequest.of(0, 1));
    if (nextEntries.isEmpty()) {
      return Optional.empty();
    }

    ResaleWaitlistEntry entry = nextEntries.get(0);
    entry.markOffered();
    seat.markAdminHeld();
    ResaleOffer offer =
        resaleOfferRepository.save(
            new ResaleOffer(
                entry,
                entry.getUserId(),
                seat.getGame(),
                seat,
                now,
                now.plusSeconds(resaleProperties.getOfferTtlSeconds())));
    notificationRequestPort.notifyResaleOfferIssued(offer);
    return Optional.of(offer);
  }

  private void reassignOrReleaseSeat(Seat offerSeat, OffsetDateTime now) {
    Seat seat =
        seatRepository
            .findByIdForUpdate(offerSeat.getId())
            .orElseThrow(() -> new BusinessException(ResaleErrorCode.RESALE_SEAT_NOT_AVAILABLE));
    if (seat.getStatus() != SeatStatus.ADMIN_HELD) {
      return;
    }
    Optional<ResaleOffer> nextOffer = issueOfferForReleasedSeat(seat, now);
    if (nextOffer.isPresent()) {
      publishSeatEvent(SeatEventType.SEAT_HELD, seat, null, nextOffer.get().getUserId(), null, now);
      return;
    }
    seat.markAvailable();
    publishSeatEvent(SeatEventType.SEAT_RELEASED, seat, null, null, null, now);
  }

  private ResaleOffer findOwnedOfferForUpdate(Long userId, Long offerId) {
    validateUserId(userId);
    ResaleOffer offer =
        resaleOfferRepository
            .findByIdForUpdate(offerId)
            .orElseThrow(() -> new BusinessException(ResaleErrorCode.RESALE_OFFER_NOT_FOUND));
    if (!offer.getUserId().equals(userId)) {
      throw new BusinessException(ResaleErrorCode.RESALE_OFFER_NOT_OWNED);
    }
    return offer;
  }

  private void validatePurchaseLimit(Long userId, Game game, OffsetDateTime now) {
    ReservationPolicySnapshot policy = reservationPolicyService.resolveForGame(game);
    long ticketUsageCount =
        reservationRepository.countTicketUsageByUserAndGame(
            userId, game.getId(), ACTIVE_PURCHASE_STATUSES, ReservationStatus.CONFIRMED, now);
    if (ticketUsageCount >= policy.maxTicketsPerUserPerGame()) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_PURCHASE_LIMIT_EXCEEDED);
    }
  }

  private ResaleOffer findLatestOffer(ResaleWaitlistEntry entry) {
    return resaleOfferRepository.findByWaitlistEntryIds(List.of(entry.getId())).stream()
        .max(Comparator.comparing(ResaleOffer::getId))
        .orElseThrow(() -> new BusinessException(ResaleErrorCode.RESALE_OFFER_NOT_FOUND));
  }

  private void validateWaitlistOwner(Long userId, ResaleWaitlistEntry entry) {
    if (!entry.getUserId().equals(userId)) {
      throw new BusinessException(ResaleErrorCode.RESALE_WAITLIST_NOT_FOUND);
    }
  }

  private void validateUserId(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private Collection<Long> toEntryIds(List<ResaleWaitlistEntry> entries) {
    return entries.stream().map(ResaleWaitlistEntry::getId).filter(Objects::nonNull).toList();
  }

  private ResaleWaitlistItemResponseDto toWaitlistItem(
      ResaleWaitlistEntry entry, ResaleOffer offer) {
    return new ResaleWaitlistItemResponseDto(
        entry.getId(),
        entry.getGame().getId(),
        entry.getSeat() == null ? null : entry.getSeat().getId(),
        entry.getPreferredSection(),
        entry.getPreferredGrade() == null ? null : entry.getPreferredGrade().name(),
        entry.getPriorityScore(),
        entry.getPaymentRetryCount(),
        entry.getStatus().name(),
        offer == null ? null : offer.getId(),
        offer == null ? null : offer.getStatus().name(),
        offer == null ? null : offer.getExpiresAt());
  }

  private int resolvePriorityScore(Long userId, Game game, OffsetDateTime now) {
    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, game, now);
    return switch (audienceType) {
      case SEASON_TICKET_HOLDER -> 40;
      case EARLY_PRESALE -> 30;
      case PRESALE -> 20;
      case RESERVED_SEAT_HOLDER, GROUP_BOOKING_MANAGER -> 10;
      default -> 0;
    };
  }

  private ResaleOfferResponseDto toOfferResponse(ResaleOffer offer) {
    return new ResaleOfferResponseDto(
        offer.getId(),
        offer.getWaitlistEntry().getId(),
        offer.getGame().getId(),
        offer.getSeat().getId(),
        offer.getStatus().name(),
        offer.getExpiresAt());
  }

  private void publishSeatEvent(
      SeatEventType eventType,
      Seat seat,
      Reservation reservation,
      Long actorUserId,
      OffsetDateTime holdExpiresAt,
      OffsetDateTime occurredAt) {
    seatEventPublisher.publish(
        new SeatStatusEvent(
            eventType,
            null,
            seat.getGame().getId(),
            seat.getId(),
            seat.getStatus().name(),
            reservation == null ? null : reservation.getStatus().name(),
            null,
            actorUserId,
            holdExpiresAt,
            occurredAt));
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
