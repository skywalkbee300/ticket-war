package com.ticketwar.backend.integration.notification;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.backend.notification.outbox.service.NotificationRequestOutboxService;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.resale.entity.ResaleOffer;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class UserNotificationRequestAdapter implements NotificationRequestPort {

  private static final DateTimeFormatter DATE_TIME_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

  private final NotificationRequestOutboxService outboxService;
  private final UserRepository userRepository;
  private final Clock clock;

  public UserNotificationRequestAdapter(
      NotificationRequestOutboxService outboxService, UserRepository userRepository, Clock clock) {
    this.outboxService = outboxService;
    this.userRepository = userRepository;
    this.clock = clock;
  }

  @Override
  public void notifyPaymentSuccess(Payment payment) {
    Reservation reservation = payment.getReservation();
    enqueue(
        "PAYMENT",
        payment.getPaymentRequestId(),
        new NotificationRequestPayload(
            reservation.getUserId(),
            NotificationType.PAYMENT_SUCCESS,
            "결제가 완료되었습니다",
            "%s vs %s 경기 %s-%s-%s 좌석 결제가 완료되었습니다."
                .formatted(
                    reservation.getGame().getHomeTeam(),
                    reservation.getGame().getAwayTeam(),
                    reservation.getSeat().getSection(),
                    reservation.getSeat().getRowLabel(),
                    reservation.getSeat().getSeatNumber()),
            "PAYMENT",
            payment.getPaymentRequestId(),
            "PAYMENT_SUCCESS:" + payment.getPaymentRequestId()));
  }

  @Override
  public void notifyPaymentFailed(Payment payment, String reason) {
    enqueuePaymentStatusNotification(
        payment,
        NotificationType.PAYMENT_FAILED,
        "결제가 완료되지 않았습니다",
        "결제 요청 %s이(가) 실패했습니다.%s 좌석을 다시 선택해 주세요."
            .formatted(payment.getPaymentRequestId(), toReasonSuffix(reason)),
        "PAYMENT_FAILED:" + payment.getPaymentRequestId());
  }

  @Override
  public void notifyPaymentCancelled(Payment payment, String reason) {
    enqueuePaymentStatusNotification(
        payment,
        NotificationType.PAYMENT_CANCELLED,
        "결제가 취소되었습니다",
        "결제 요청 %s이(가) 취소되었습니다.%s".formatted(payment.getPaymentRequestId(), toReasonSuffix(reason)),
        "PAYMENT_CANCELLED:" + payment.getPaymentRequestId());
  }

  @Override
  public void notifyRefundCompleted(Payment payment, String reason) {
    enqueuePaymentStatusNotification(
        payment,
        NotificationType.REFUND_COMPLETED,
        "취소/환불이 완료되었습니다",
        "결제 요청 %s의 취소/환불 처리가 완료되었습니다.%s"
            .formatted(payment.getPaymentRequestId(), toReasonSuffix(reason)),
        "REFUND_COMPLETED:" + payment.getPaymentRequestId());
  }

  @Override
  public void notifyGameCanceled(Game game, Collection<Long> userIds, String reason) {
    LinkedHashSet<Long> recipients = uniqueUserIds(userIds);
    Map<Long, User> contacts = contactsByUserId(recipients);
    for (Long userId : recipients) {
      enqueueWithContact(
          "GAME",
          String.valueOf(game.getId()),
          new NotificationRequestPayload(
              userId,
              NotificationType.GAME_CANCELED,
              "경기가 취소되었습니다",
              "%s vs %s 경기가 취소되었습니다.%s 관련 예매는 운영 정책에 따라 취소/환불 처리됩니다."
                  .formatted(game.getHomeTeam(), game.getAwayTeam(), toReasonSuffix(reason)),
              "GAME",
              String.valueOf(game.getId()),
              "GAME_CANCELED:" + game.getId() + ":" + userId),
          contacts.get(userId));
    }
  }

  @Override
  public void notifyGamePostponed(Game game, Collection<Long> userIds, String reason) {
    String startsAt = game.getStartsAt().format(DATE_TIME_FORMATTER);
    LinkedHashSet<Long> recipients = uniqueUserIds(userIds);
    Map<Long, User> contacts = contactsByUserId(recipients);
    for (Long userId : recipients) {
      enqueueWithContact(
          "GAME",
          String.valueOf(game.getId()),
          new NotificationRequestPayload(
              userId,
              NotificationType.GAME_POSTPONED,
              "경기 일정이 변경되었습니다",
              "%s vs %s 경기가 %s로 연기되었습니다.%s"
                  .formatted(
                      game.getHomeTeam(), game.getAwayTeam(), startsAt, toReasonSuffix(reason)),
              "GAME",
              String.valueOf(game.getId()),
              "GAME_POSTPONED:" + game.getId() + ":" + userId + ":" + game.getStartsAt()),
          contacts.get(userId));
    }
  }

  @Override
  public void notifyTicketIssued(Payment payment, Ticket ticket) {
    Reservation reservation = payment.getReservation();
    enqueue(
        "TICKET",
        ticket.getTicketNumber(),
        new NotificationRequestPayload(
            reservation.getUserId(),
            NotificationType.TICKET_ISSUED,
            "티켓이 발권되었습니다",
            "%s vs %s 경기 %s-%s-%s 좌석 티켓이 발권되었습니다."
                .formatted(
                    reservation.getGame().getHomeTeam(),
                    reservation.getGame().getAwayTeam(),
                    reservation.getSeat().getSection(),
                    reservation.getSeat().getRowLabel(),
                    reservation.getSeat().getSeatNumber()),
            "TICKET",
            ticket.getTicketNumber(),
            "TICKET_ISSUED:" + payment.getPaymentRequestId()));
  }

  @Override
  public void notifyTicketGiftRequested(Ticket ticket, Long senderUserId, Long recipientUserId) {
    Reservation reservation = ticket.getReservation();
    String giftRequestKey = toGiftRequestKey(ticket);
    enqueue(
        "TICKET",
        ticket.getTicketNumber(),
        new NotificationRequestPayload(
            recipientUserId,
            NotificationType.TICKET_GIFT_REQUESTED,
            "티켓 선물이 도착했습니다",
            "%s vs %s 경기 %s-%s-%s 좌석 선물이 도착했습니다. 내 티켓에서 수락 또는 거절할 수 있습니다."
                .formatted(
                    reservation.getGame().getHomeTeam(),
                    reservation.getGame().getAwayTeam(),
                    reservation.getSeat().getSection(),
                    reservation.getSeat().getRowLabel(),
                    reservation.getSeat().getSeatNumber()),
            "TICKET",
            ticket.getTicketNumber(),
            "TICKET_GIFT_REQUESTED:" + giftRequestKey + ":" + recipientUserId));
  }

  @Override
  public void notifyTicketGiftAccepted(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    enqueue(
        "TICKET",
        ticket.getTicketNumber(),
        new NotificationRequestPayload(
            senderUserId,
            NotificationType.TICKET_GIFT_ACCEPTED,
            "티켓 선물이 수락되었습니다",
            "보낸 티켓 선물을 받는 사용자가 수락했습니다.",
            "TICKET",
            ticket.getTicketNumber(),
            "TICKET_GIFT_ACCEPTED:" + giftRequestKey + ":" + recipientUserId));
  }

  @Override
  public void notifyTicketGiftDeclined(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    enqueue(
        "TICKET",
        ticket.getTicketNumber(),
        new NotificationRequestPayload(
            senderUserId,
            NotificationType.TICKET_GIFT_DECLINED,
            "티켓 선물이 거절되었습니다",
            "보낸 티켓 선물을 받는 사용자가 거절했습니다.",
            "TICKET",
            ticket.getTicketNumber(),
            "TICKET_GIFT_DECLINED:" + giftRequestKey + ":" + recipientUserId));
  }

  @Override
  public void notifyTicketGiftRevoked(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    enqueue(
        "TICKET",
        ticket.getTicketNumber(),
        new NotificationRequestPayload(
            recipientUserId,
            NotificationType.TICKET_GIFT_REVOKED,
            "티켓 선물이 회수되었습니다",
            "도착했던 티켓 선물을 보낸 사용자가 회수했습니다.",
            "TICKET",
            ticket.getTicketNumber(),
            "TICKET_GIFT_REVOKED:" + giftRequestKey + ":" + recipientUserId));
  }

  @Override
  public void notifyTicketGiftExpired(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    enqueue(
        "TICKET",
        ticket.getTicketNumber(),
        new NotificationRequestPayload(
            senderUserId,
            NotificationType.TICKET_GIFT_EXPIRED,
            "티켓 선물이 만료되었습니다",
            "보낸 티켓 선물 요청이 만료되었습니다.",
            "TICKET",
            ticket.getTicketNumber(),
            "TICKET_GIFT_EXPIRED:SENDER:" + giftRequestKey + ":" + senderUserId));
    enqueue(
        "TICKET",
        ticket.getTicketNumber(),
        new NotificationRequestPayload(
            recipientUserId,
            NotificationType.TICKET_GIFT_EXPIRED,
            "티켓 선물이 만료되었습니다",
            "도착했던 티켓 선물 요청이 만료되었습니다.",
            "TICKET",
            ticket.getTicketNumber(),
            "TICKET_GIFT_EXPIRED:RECIPIENT:" + giftRequestKey + ":" + recipientUserId));
  }

  @Override
  public void notifyResaleOfferIssued(ResaleOffer offer) {
    enqueue(
        "RESALE_OFFER",
        String.valueOf(offer.getId()),
        new NotificationRequestPayload(
            offer.getUserId(),
            NotificationType.RESALE_OFFERED,
            "취소표 구매 기회가 도착했습니다",
            "%s vs %s 경기 %s-%s-%s 좌석 취소표 구매 기회가 배정되었습니다. %s까지 수락할 수 있습니다."
                .formatted(
                    offer.getGame().getHomeTeam(),
                    offer.getGame().getAwayTeam(),
                    offer.getSeat().getSection(),
                    offer.getSeat().getRowLabel(),
                    offer.getSeat().getSeatNumber(),
                    offer.getExpiresAt().format(DATE_TIME_FORMATTER)),
            "RESALE_OFFER",
            String.valueOf(offer.getId()),
            "RESALE_OFFERED:" + offer.getId()));
  }

  @Override
  public void notifyResaleOfferAccepted(ResaleOffer offer) {
    enqueueResaleOfferStatus(
        offer,
        NotificationType.RESALE_OFFER_ACCEPTED,
        "취소표 offer를 수락했습니다",
        "취소표 offer를 수락했습니다. 결제를 완료하면 예매가 확정됩니다.",
        "RESALE_OFFER_ACCEPTED:" + offer.getId());
  }

  @Override
  public void notifyResaleOfferDeclined(ResaleOffer offer) {
    enqueueResaleOfferStatus(
        offer,
        NotificationType.RESALE_OFFER_DECLINED,
        "취소표 offer를 거절했습니다",
        "취소표 offer를 거절했습니다. 해당 좌석 구매 기회는 다음 대기자에게 넘어갑니다.",
        "RESALE_OFFER_DECLINED:" + offer.getId());
  }

  @Override
  public void notifyResaleOfferExpired(ResaleOffer offer) {
    enqueueResaleOfferStatus(
        offer,
        NotificationType.RESALE_OFFER_EXPIRED,
        "취소표 offer가 만료되었습니다",
        "취소표 offer 수락 시간이 지나 구매 기회가 만료되었습니다.",
        "RESALE_OFFER_EXPIRED:" + offer.getId());
  }

  @Override
  public void notifyInquiryAnswered(Long userId, Long inquiryId, String subject) {
    enqueue(
        "SUPPORT_INQUIRY",
        String.valueOf(inquiryId),
        new NotificationRequestPayload(
            userId,
            NotificationType.INQUIRY_ANSWERED,
            "문의 답변이 등록되었습니다",
            "문의 \"%s\"에 대한 답변이 등록되었습니다. 고객지원 페이지에서 확인할 수 있습니다.".formatted(subject),
            "SUPPORT_INQUIRY",
            String.valueOf(inquiryId),
            "INQUIRY_ANSWERED:" + inquiryId));
  }

  private void enqueuePaymentStatusNotification(
      Payment payment,
      NotificationType notificationType,
      String title,
      String body,
      String dedupeKey) {
    enqueue(
        "PAYMENT",
        payment.getPaymentRequestId(),
        new NotificationRequestPayload(
            payment.getReservation().getUserId(),
            notificationType,
            title,
            body,
            "PAYMENT",
            payment.getPaymentRequestId(),
            dedupeKey));
  }

  private void enqueueResaleOfferStatus(
      ResaleOffer offer,
      NotificationType notificationType,
      String title,
      String body,
      String dedupeKey) {
    enqueue(
        "RESALE_OFFER",
        String.valueOf(offer.getId()),
        new NotificationRequestPayload(
            offer.getUserId(),
            notificationType,
            title,
            body,
            "RESALE_OFFER",
            String.valueOf(offer.getId()),
            dedupeKey));
  }

  private void enqueue(String sourceType, String sourceId, NotificationRequestPayload payload) {
    User recipient = userRepository.findById(payload.userId()).orElse(null);
    enqueueWithContact(sourceType, sourceId, payload, recipient);
  }

  private void enqueueWithContact(
      String sourceType, String sourceId, NotificationRequestPayload payload, User recipient) {
    NotificationRequestPayload enrichedPayload =
        recipient == null
            ? payload
            : payload.withRecipientContact(
                recipient.getEmail(), recipient.getPhoneNumber(), OffsetDateTime.now(clock));
    outboxService.enqueue(sourceType, sourceId, enrichedPayload);
  }

  private Map<Long, User> contactsByUserId(Collection<Long> userIds) {
    if (userIds.isEmpty()) {
      return Map.of();
    }
    return userRepository.findAllById(userIds).stream()
        .collect(Collectors.toMap(User::getId, Function.identity()));
  }

  private LinkedHashSet<Long> uniqueUserIds(Collection<Long> userIds) {
    LinkedHashSet<Long> uniqueUserIds = new LinkedHashSet<>();
    if (userIds == null) {
      return uniqueUserIds;
    }
    for (Long userId : userIds) {
      if (userId != null) {
        uniqueUserIds.add(userId);
      }
    }
    return uniqueUserIds;
  }

  private String toReasonSuffix(String reason) {
    if (reason == null || reason.isBlank()) {
      return "";
    }
    return " 사유: " + reason.trim();
  }

  private String toGiftRequestKey(Ticket ticket) {
    if (ticket.getGiftRequestedAt() == null) {
      return ticket.getTicketNumber();
    }
    return ticket.getTicketNumber() + ":" + ticket.getGiftRequestedAt();
  }
}
