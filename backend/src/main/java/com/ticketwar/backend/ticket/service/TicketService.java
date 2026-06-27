package com.ticketwar.backend.ticket.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.notification.service.UserNotificationService;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.dto.TicketGiftRequestDto;
import com.ticketwar.backend.ticket.dto.TicketListResponseDto;
import com.ticketwar.backend.ticket.dto.TicketResponseDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketStatus;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

  private static final Logger log = LoggerFactory.getLogger(TicketService.class);
  private static final int TICKET_QR_VERSION = 1;

  private final TicketRepository ticketRepository;
  private final TicketQrCodec ticketQrCodec;
  private final UserNotificationService userNotificationService;
  private final UserRepository userRepository;

  public TicketService(
      TicketRepository ticketRepository,
      TicketQrCodec ticketQrCodec,
      UserNotificationService userNotificationService,
      UserRepository userRepository) {
    this.ticketRepository = ticketRepository;
    this.ticketQrCodec = ticketQrCodec;
    this.userNotificationService = userNotificationService;
    this.userRepository = userRepository;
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
              userNotificationService.notifyTicketIssued(payment, saved);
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
        ticketRepository.findByUserId(userId).stream().map(this::toTicketResponse).toList();
    return new TicketListResponseDto(tickets);
  }

  @Transactional(readOnly = true)
  public TicketResponseDto getMyTicket(Long userId, String ticketNumber) {
    validateUserId(userId);
    Ticket ticket =
        ticketRepository
            .findByTicketNumber(ticketNumber)
            .orElseThrow(() -> new BusinessException(TicketErrorCode.TICKET_NOT_FOUND));
    if (!ticket.getCurrentOwnerUserId().equals(userId)) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_OWNED);
    }
    return toTicketResponse(ticket);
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
    Reservation reservation = ticket.getReservation();
    if (!ticket.getCurrentOwnerUserId().equals(senderUserId)) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_OWNED);
    }
    if (ticket.getStatus() != TicketStatus.ISSUED) {
      throw new BusinessException(TicketErrorCode.TICKET_NOT_GIFTABLE);
    }

    User recipient =
        userRepository
            .findByEmail(request.recipientEmail().trim())
            .orElseThrow(
                () -> new BusinessException(TicketErrorCode.TICKET_GIFT_RECIPIENT_NOT_FOUND));
    if (recipient.getId().equals(senderUserId)) {
      throw new BusinessException(TicketErrorCode.TICKET_GIFT_SELF_NOT_ALLOWED);
    }

    ticket.markGifted(senderUserId, recipient.getId(), request.message(), generateQrNonce());

    log.info(
        "Ticket gifted: ticketNumber={}, fromUserId={}, toUserId={}, gameId={}, seatId={}, traceId={}",
        ticket.getTicketNumber(),
        senderUserId,
        recipient.getId(),
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        MDC.get("traceId"));

    return toTicketResponse(ticket, false);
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

  private TicketResponseDto toTicketResponse(Ticket ticket) {
    return toTicketResponse(ticket, true);
  }

  private TicketResponseDto toTicketResponse(Ticket ticket, boolean includeQrToken) {
    Reservation reservation = ticket.getReservation();
    String qrToken = null;
    if (includeQrToken && ticket.getStatus() == TicketStatus.ISSUED) {
      qrToken =
          ticketQrCodec.encode(
              new TicketQrCodec.TicketQrPayload(
                  TICKET_QR_VERSION, ticket.getTicketNumber(), ticket.getQrNonce()));
    }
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
        ticket.getStatus().name(),
        ticket.getIssuedAt(),
        ticket.getCheckedInAt(),
        ticket.isGifted(),
        ticket.getGiftedFromUserId(),
        ticket.getGiftedToUserId(),
        ticket.getGiftedAt(),
        ticket.getGiftMessage(),
        qrToken);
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
}
