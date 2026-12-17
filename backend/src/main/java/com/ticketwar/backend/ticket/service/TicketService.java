package com.ticketwar.backend.ticket.service;

import com.ticketwar.backend.booking.service.BookingChannelDisplay;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.dto.TicketGiftRequestDto;
import com.ticketwar.backend.ticket.dto.TicketListResponseDto;
import com.ticketwar.backend.ticket.dto.TicketResponseDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketGiftStatus;
import com.ticketwar.backend.ticket.entity.TicketStatus;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

  private static final Logger log = LoggerFactory.getLogger(TicketService.class);
  private static final int TICKET_QR_VERSION = 1;
  private static final int GIFT_EXPIRE_BATCH_SIZE = 200;
  private static final long GIFT_REQUEST_TTL_HOURS = 24;

  private final TicketRepository ticketRepository;
  private final TicketQrCodec ticketQrCodec;
  private final NotificationRequestPort notificationRequestPort;
  private final UserRepository userRepository;
  private final Clock clock;

  public TicketService(
      TicketRepository ticketRepository,
      TicketQrCodec ticketQrCodec,
      NotificationRequestPort notificationRequestPort,
      UserRepository userRepository,
      Clock clock) {
    this.ticketRepository = ticketRepository;
    this.ticketQrCodec = ticketQrCodec;
    this.notificationRequestPort = notificationRequestPort;
    this.userRepository = userRepository;
    this.clock = clock;
  }

  @Transactional
  public Ticket issueForPaymentSuccess(Payment payment) {
    Reservation reservation = payment.getReservation();
    if (payment.getStatus() != PaymentStatus.SUCCESS
        || reservation.getStatus() != ReservationStatus.CONFIRMED) {
      throw new BusinessException(TicketErrorCode.TICKET_PAYMENT_NOT_CONFIRMED);
    }
    if (payment.getId() == null) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    return ticketRepository
        .findByPaymentId(payment.getId())
        .orElseGet(
            () -> {
              Ticket newTicket =
                  new Ticket(reservation, payment, generateTicketNumber(), generateQrNonce());
              Ticket saved = ticketRepository.save(newTicket);
              notificationRequestPort.notifyTicketIssued(payment, saved);
              log.info(
                  "Ticket issued: ticketNumber={}, paymentRequestId={}, reservationId={}, userId={}, gameId={}, seatId={}, traceId={}",
                  saved.getTicketNumber(),
                  payment.getPaymentRequestId(),
                  reservation.getId(),
                  reservation.getUserId(),
                  reservation.getGame().getId(),
                  reservation.getSeat().getId(),
                  MDC.get("traceId"));
              return saved;
            });
  }

  @Transactional
  public void cancelIssuedTicketByPayment(
      Payment payment, String reason, String actorType, Long actorId) {
    if (payment.getId() == null) {
      return;
    }

    Ticket ticket = ticketRepository.findByPaymentId(payment.getId()).orElse(null);
    if (ticket == null || ticket.getStatus() == TicketStatus.CANCELLED) {
      return;
    }

    ticket.markCancelled();
    log.info(
        "Ticket cancelled: ticketNumber={}, paymentRequestId={}, actorType={}, actorId={}, reason={}, traceId={}",
        ticket.getTicketNumber(),
        payment.getPaymentRequestId(),
        actorType,
        actorId,
        reason,
        MDC.get("traceId"));
  }

  @Transactional(readOnly = true)
  public TicketListResponseDto getMyTickets(Long userId) {
    validateUserId(userId);
    List<TicketResponseDto> tickets =
        ticketRepository.findByUserId(userId).stream()
            .map(ticket -> toTicketResponse(ticket, userId))
            .toList();
    return new TicketListResponseDto(tickets);
  }

  @Transactional(readOnly = true)
  public TicketResponseDto getMyTicket(Long userId, String ticketNumber) {
    validateUserId(userId);
    Ticket ticket =
        ticketRepository
            .findByTicketNumber(ticketNumber)
            .orElseThrow(() -> new BusinessException(TicketErrorCode.TICKET_NOT_FOUND));
    if (!canViewTicket(ticket, userId)) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_OWNED);
    }
    return toTicketResponse(ticket, userId);
  }

  @Transactional
  public TicketResponseDto giftTicket(
      Long senderUserId, String ticketNumber, TicketGiftRequestDto request) {
    validateUserId(senderUserId);
    if (request == null || request.recipientEmail() == null || request.recipientEmail().isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    Ticket ticket =
        ticketRepository
            .findByTicketNumberForUpdate(ticketNumber)
            .orElseThrow(() -> new BusinessException(TicketErrorCode.TICKET_NOT_FOUND));
    OffsetDateTime now = now();
    expireGiftIfNeeded(ticket, now, true);
    Reservation reservation = ticket.getReservation();
    if (!ticket.getCurrentOwnerUserId().equals(senderUserId)) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_OWNED);
    }
    if (ticket.getStatus() != TicketStatus.ISSUED) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_GIFTABLE);
    }
    if (!ticket.supportsMobileQr()) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_GIFTABLE);
    }
    if (ticket.isGiftPending()) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_ALREADY_PENDING);
    }
    requireUnusedGiftTransfer(ticket);

    User recipient =
        userRepository
            .findByEmail(request.recipientEmail().trim())
            .orElseThrow(
                () -> new BusinessException(TicketErrorCode.TICKET_GIFT_RECIPIENT_NOT_FOUND));
    if (recipient.getId().equals(senderUserId)) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_SELF_NOT_ALLOWED);
    }

    ticket.requestGift(
        senderUserId,
        recipient.getId(),
        request.message(),
        now,
        now.plusHours(GIFT_REQUEST_TTL_HOURS));
    notificationRequestPort.notifyTicketGiftRequested(ticket, senderUserId, recipient.getId());

    log.info(
        "Ticket gift requested: ticketNumber={}, fromUserId={}, toUserId={}, gameId={}, seatId={}, expiresAt={}, traceId={}",
        ticket.getTicketNumber(),
        senderUserId,
        recipient.getId(),
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        ticket.getGiftExpiresAt(),
        MDC.get("traceId"));

    return toTicketResponse(ticket, senderUserId, false);
  }

  @Transactional
  public TicketResponseDto acceptGift(Long recipientUserId, String ticketNumber) {
    validateUserId(recipientUserId);
    Ticket ticket = findTicketForGiftAction(ticketNumber);
    OffsetDateTime now = now();
    validatePendingGift(ticket, now);
    requireUnusedGiftTransfer(ticket);
    if (!recipientUserId.equals(ticket.getGiftedToUserId())) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_RECIPIENT_ONLY);
    }

    Long senderUserId = ticket.getGiftedFromUserId();
    ticket.acceptGift(now, generateQrNonce());
    notificationRequestPort.notifyTicketGiftAccepted(ticket, senderUserId, recipientUserId);

    log.info(
        "Ticket gift accepted: ticketNumber={}, fromUserId={}, toUserId={}, traceId={}",
        ticket.getTicketNumber(),
        senderUserId,
        recipientUserId,
        MDC.get("traceId"));
    return toTicketResponse(ticket, recipientUserId);
  }

  @Transactional
  public TicketResponseDto declineGift(Long recipientUserId, String ticketNumber) {
    validateUserId(recipientUserId);
    Ticket ticket = findTicketForGiftAction(ticketNumber);
    OffsetDateTime now = now();
    validatePendingGift(ticket, now);
    if (!recipientUserId.equals(ticket.getGiftedToUserId())) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_RECIPIENT_ONLY);
    }

    Long senderUserId = ticket.getGiftedFromUserId();
    ticket.declineGift(now);
    notificationRequestPort.notifyTicketGiftDeclined(ticket, senderUserId, recipientUserId);

    log.info(
        "Ticket gift declined: ticketNumber={}, fromUserId={}, toUserId={}, traceId={}",
        ticket.getTicketNumber(),
        senderUserId,
        recipientUserId,
        MDC.get("traceId"));
    return toTicketResponse(ticket, recipientUserId, false);
  }

  @Transactional
  public TicketResponseDto revokeGift(Long senderUserId, String ticketNumber) {
    validateUserId(senderUserId);
    Ticket ticket = findTicketForGiftAction(ticketNumber);
    OffsetDateTime now = now();
    validatePendingGift(ticket, now);
    if (!senderUserId.equals(ticket.getGiftedFromUserId())) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_SENDER_ONLY);
    }

    Long recipientUserId = ticket.getGiftedToUserId();
    ticket.revokeGift(now);
    notificationRequestPort.notifyTicketGiftRevoked(ticket, senderUserId, recipientUserId);

    log.info(
        "Ticket gift revoked: ticketNumber={}, fromUserId={}, toUserId={}, traceId={}",
        ticket.getTicketNumber(),
        senderUserId,
        recipientUserId,
        MDC.get("traceId"));
    return toTicketResponse(ticket, senderUserId);
  }

  @Transactional
  public int expireGiftRequests() {
    OffsetDateTime now = now();
    List<Long> expiredIds =
        ticketRepository.findExpiredGiftRequestIds(
            TicketGiftStatus.PENDING, now, PageRequest.of(0, GIFT_EXPIRE_BATCH_SIZE));
    int expiredCount = 0;
    for (Long ticketId : expiredIds) {
      Ticket ticket =
          ticketRepository
              .findByIdForUpdate(ticketId)
              .orElseThrow(() -> new BusinessException(TicketErrorCode.TICKET_NOT_FOUND));
      if (expireGiftIfNeeded(ticket, now, true)) {
        expiredCount++;
      }
    }
    return expiredCount;
  }

  @Transactional
  public TicketVerifyResponseDto verifyAndCheckIn(Long adminId, String qrToken, String gate) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    TicketQrCodec.TicketQrPayload payload = ticketQrCodec.decodeAndValidate(qrToken);
    Ticket ticket =
        ticketRepository
            .findByTicketNumberForUpdate(payload.ticketNumber())
            .orElseThrow(() -> new BusinessException(TicketErrorCode.TICKET_NOT_FOUND));

    if (!ticket.getQrNonce().equals(payload.qrNonce()) || payload.version() != TICKET_QR_VERSION) {
      throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
    }
    if (!ticket.supportsMobileQr()) {
      throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
    }
    if (ticket.getStatus() == TicketStatus.CANCELLED) {
      throw new BusinessException(TicketErrorCode.TICKET_CANCELLED);
    }
    if (ticket.getStatus() == TicketStatus.CHECKED_IN) {
      throw new BusinessException(TicketErrorCode.TICKET_ALREADY_CHECKED_IN);
    }

    ticket.markCheckedIn(adminId, normalizeGate(gate));

    Reservation reservation = ticket.getReservation();
    log.info(
        "Ticket checked-in: ticketNumber={}, adminId={}, gameId={}, seatId={}, userId={}, gate={}, traceId={}",
        ticket.getTicketNumber(),
        adminId,
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        reservation.getUserId(),
        ticket.getCheckedInGate(),
        MDC.get("traceId"));

    return new TicketVerifyResponseDto(
        ticket.getTicketNumber(),
        true,
        ticket.getStatus().name(),
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        ticket.getCheckedInGate(),
        ticket.getCheckedInAt());
  }

  private Ticket findTicketForGiftAction(String ticketNumber) {
    return ticketRepository
        .findByTicketNumberForUpdate(ticketNumber)
        .orElseThrow(() -> new BusinessException(TicketErrorCode.TICKET_NOT_FOUND));
  }

  @Transactional
  public void returnGift(Long userId, String ticketNumber) {
    validateUserId(userId);
    Ticket ticket = findTicketForGiftAction(ticketNumber);
    if (ticket.getGiftStatus() != TicketGiftStatus.ACCEPTED
        || ticket.getStatus() != TicketStatus.ISSUED
        || !ticket.supportsMobileQr()
        || "CANCELED".equals(ticket.getReservation().getGame().getStatus().name())) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_GIFTABLE);
    }
    if (!userId.equals(ticket.getGiftedToUserId())
        || !userId.equals(ticket.getCurrentOwnerUserId())) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_RECIPIENT_ONLY);
    }
    ticket.returnGift(now(), generateQrNonce());
  }

  private void requireUnusedGiftTransfer(Ticket ticket) {
    if (ticket.hasCompletedGiftTransfer()
        || "CANCELED".equals(ticket.getReservation().getGame().getStatus().name())) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_GIFTABLE);
    }
  }

  private void validatePendingGift(Ticket ticket, OffsetDateTime now) {
    if (ticket.getStatus() != TicketStatus.ISSUED) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_GIFTABLE);
    }
    if (!ticket.supportsMobileQr()) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_GIFTABLE);
    }
    if (!ticket.isGiftPending()) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_NOT_PENDING);
    }
    if (expireGiftIfNeeded(ticket, now, true)) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_EXPIRED);
    }
  }

  private boolean expireGiftIfNeeded(Ticket ticket, OffsetDateTime now, boolean notify) {
    if (!ticket.isGiftExpired(now)) {
      return false;
    }
    Long senderUserId = ticket.getGiftedFromUserId();
    Long recipientUserId = ticket.getGiftedToUserId();
    ticket.expireGift(now);
    if (notify) {
      notificationRequestPort.notifyTicketGiftExpired(ticket, senderUserId, recipientUserId);
    }
    return true;
  }

  private boolean canViewTicket(Ticket ticket, Long userId) {
    return ticket.getCurrentOwnerUserId().equals(userId)
        || (ticket.isGiftPending() && userId.equals(ticket.getGiftedToUserId()));
  }

  private TicketResponseDto toTicketResponse(Ticket ticket, Long viewerUserId) {
    return toTicketResponse(ticket, viewerUserId, canExposeQrToken(ticket, viewerUserId));
  }

  private TicketResponseDto toTicketResponse(
      Ticket ticket, Long viewerUserId, boolean includeQrToken) {
    Reservation reservation = ticket.getReservation();
    String qrToken = null;
    if (includeQrToken && ticket.getStatus() == TicketStatus.ISSUED && ticket.supportsMobileQr()) {
      qrToken =
          ticketQrCodec.encode(
              new TicketQrCodec.TicketQrPayload(
                  TICKET_QR_VERSION, ticket.getTicketNumber(), ticket.getQrNonce()));
    }
    OffsetDateTime now = now();
    TicketGiftStatus giftStatus =
        ticket.isGiftExpired(now) ? TicketGiftStatus.EXPIRED : ticket.getGiftStatus();
    boolean pendingForViewer =
        ticket.getStatus() == TicketStatus.ISSUED
            && giftStatus == TicketGiftStatus.PENDING
            && viewerUserId != null
            && !ticket.isGiftExpired(now);
    boolean recipientViewer = pendingForViewer && viewerUserId.equals(ticket.getGiftedToUserId());
    boolean senderViewer = pendingForViewer && viewerUserId.equals(ticket.getGiftedFromUserId());
    return new TicketResponseDto(
        ticket.getTicketNumber(),
        ticket.getPayment().getPaymentRequestId(),
        reservation.getGame().getId(),
        reservation.getGame().getStadiumName(),
        reservation.getGame().getHomeTeam(),
        reservation.getGame().getAwayTeam(),
        reservation.getGame().getStartsAt(),
        reservation.getGame().getStatus().name(),
        reservation.getGame().getStatusReason(),
        reservation.getSeat().getId(),
        reservation.getSeat().getSection(),
        reservation.getSeat().getRowLabel(),
        reservation.getSeat().getSeatNumber(),
        reservation.getBookingChannel().name(),
        BookingChannelDisplay.label(reservation.getBookingChannel()),
        BookingChannelDisplay.guide(reservation.getBookingChannel()),
        BookingChannelDisplay.paymentDisplayText(
            reservation.getBookingChannel(), ticket.getPayment().getAmount()),
        reservation.getTicketType().name(),
        reservation.getPriceSnapshot(),
        reservation.getBasePriceSnapshot(),
        reservation.getDiscountAmountSnapshot(),
        reservation.getPromotionCode(),
        reservation.getPromotionDiscountAmountSnapshot(),
        ticket.getDeliveryMethod().name(),
        ticket.getDeliveryMethod().getLabel(),
        ticket.getDeliveryMethod().getGuide(),
        ticket.getStatus().name(),
        ticket.getIssuedAt(),
        ticket.getCheckedInAt(),
        ticket.isGifted(),
        ticket.getGiftedFromUserId(),
        ticket.getGiftedToUserId(),
        giftStatus.name(),
        ticket.getGiftRequestedAt(),
        ticket.getGiftRespondedAt(),
        ticket.getGiftExpiresAt(),
        ticket.getGiftedAt(),
        ticket.getGiftMessage(),
        recipientViewer,
        recipientViewer,
        senderViewer,
        ticket.hasCompletedGiftTransfer(),
        giftStatus == TicketGiftStatus.ACCEPTED
            && canExposeQrToken(ticket, viewerUserId)
            && viewerUserId.equals(ticket.getGiftedToUserId())
            && !"CANCELED".equals(reservation.getGame().getStatus().name()),
        qrToken);
  }

  private boolean canExposeQrToken(Ticket ticket, Long viewerUserId) {
    return viewerUserId != null
        && ticket.getStatus() == TicketStatus.ISSUED
        && ticket.supportsMobileQr()
        && ticket.getCurrentOwnerUserId().equals(viewerUserId);
  }

  private void validateUserId(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private String normalizeGate(String gate) {
    if (gate == null || gate.isBlank()) {
      return null;
    }
    return gate.trim();
  }

  private String generateTicketNumber() {
    return "tk_" + UUID.randomUUID().toString().replace("-", "");
  }

  private String generateQrNonce() {
    return UUID.randomUUID().toString().replace("-", "");
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
