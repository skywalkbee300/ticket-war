package com.ticketwar.backend.notification.service;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import com.ticketwar.backend.notification.dto.UserNotificationItemResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationListResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadAllResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationUnreadCountResponseDto;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.resale.entity.ResaleOffer;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserNotificationService {

  private static final DateTimeFormatter DATE_TIME_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

  private final UserNotificationRepository userNotificationRepository;
  private final UserRepository userRepository;
  private final NotificationEmailSender notificationEmailSender;
  private final NotificationEmailProperties emailProperties;

  public UserNotificationService(
      UserNotificationRepository userNotificationRepository,
      UserRepository userRepository,
      NotificationEmailSender notificationEmailSender,
      NotificationEmailProperties emailProperties) {
    this.userNotificationRepository = userNotificationRepository;
    this.userRepository = userRepository;
    this.notificationEmailSender = notificationEmailSender;
    this.emailProperties = emailProperties;
  }

  @Transactional(readOnly = true)
  public UserNotificationListResponseDto getMyNotifications(Long userId) {
    validateUserId(userId);
    return new UserNotificationListResponseDto(
        userNotificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
            .map(this::toItemResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public UserNotificationUnreadCountResponseDto getUnreadCount(Long userId) {
    validateUserId(userId);
    return new UserNotificationUnreadCountResponseDto(
        userNotificationRepository.countByUserIdAndReadFalse(userId));
  }

  @Transactional
  public UserNotificationReadResponseDto markRead(Long userId, Long notificationId) {
    validateUserId(userId);
    UserNotification notification =
        userNotificationRepository
            .findByIdAndUserId(notificationId, userId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    notification.markRead(OffsetDateTime.now());
    return new UserNotificationReadResponseDto(
        notification.getId(), notification.isRead(), notification.getReadAt());
  }

  @Transactional
  public UserNotificationReadAllResponseDto markAllRead(Long userId) {
    validateUserId(userId);
    OffsetDateTime readAt = OffsetDateTime.now();
    var unreadNotifications = userNotificationRepository.findByUserIdAndReadFalse(userId);
    unreadNotifications.forEach(notification -> notification.markRead(readAt));
    return new UserNotificationReadAllResponseDto(unreadNotifications.size(), readAt);
  }

  public void notifyPaymentSuccess(Payment payment) {
    Reservation reservation = payment.getReservation();
    saveIfAbsent(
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
        "PAYMENT_SUCCESS:" + payment.getPaymentRequestId());
  }

  public void notifyPaymentCancelled(Payment payment, String reason) {
    Reservation reservation = payment.getReservation();
    saveIfAbsent(
        reservation.getUserId(),
        NotificationType.PAYMENT_CANCELLED,
        "결제가 취소되었습니다",
        "결제 요청 %s이(가) 취소되었습니다.%s".formatted(payment.getPaymentRequestId(), toReasonSuffix(reason)),
        "PAYMENT",
        payment.getPaymentRequestId(),
        "PAYMENT_CANCELLED:" + payment.getPaymentRequestId());
  }

  public void notifyRefundCompleted(Payment payment, String reason) {
    Reservation reservation = payment.getReservation();
    saveIfAbsent(
        reservation.getUserId(),
        NotificationType.REFUND_COMPLETED,
        "취소/환불이 완료되었습니다",
        "결제 요청 %s의 취소/환불 처리가 완료되었습니다.%s"
            .formatted(payment.getPaymentRequestId(), toReasonSuffix(reason)),
        "PAYMENT",
        payment.getPaymentRequestId(),
        "REFUND_COMPLETED:" + payment.getPaymentRequestId());
  }

  public void notifyGameCanceled(Game game, Collection<Long> userIds, String reason) {
    for (Long userId : uniqueUserIds(userIds)) {
      saveIfAbsent(
          userId,
          NotificationType.GAME_CANCELED,
          "경기가 취소되었습니다",
          "%s vs %s 경기가 취소되었습니다.%s 관련 예매는 운영 정책에 따라 취소/환불 처리됩니다."
              .formatted(game.getHomeTeam(), game.getAwayTeam(), toReasonSuffix(reason)),
          "GAME",
          String.valueOf(game.getId()),
          "GAME_CANCELED:" + game.getId() + ":" + userId);
    }
  }

  public void notifyGamePostponed(Game game, Collection<Long> userIds, String reason) {
    String startsAt = game.getStartsAt().format(DATE_TIME_FORMATTER);
    for (Long userId : uniqueUserIds(userIds)) {
      saveIfAbsent(
          userId,
          NotificationType.GAME_POSTPONED,
          "경기 일정이 변경되었습니다",
          "%s vs %s 경기가 %s로 연기되었습니다.%s"
              .formatted(game.getHomeTeam(), game.getAwayTeam(), startsAt, toReasonSuffix(reason)),
          "GAME",
          String.valueOf(game.getId()),
          "GAME_POSTPONED:" + game.getId() + ":" + userId + ":" + game.getStartsAt());
    }
  }

  public void notifyTicketIssued(Payment payment, Ticket ticket) {
    Reservation reservation = payment.getReservation();
    saveIfAbsent(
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
        "TICKET_ISSUED:" + payment.getPaymentRequestId());
  }

  public void notifyTicketGiftRequested(Ticket ticket, Long senderUserId, Long recipientUserId) {
    Reservation reservation = ticket.getReservation();
    String giftRequestKey = toGiftRequestKey(ticket);
    saveIfAbsent(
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
        "TICKET_GIFT_REQUESTED:" + giftRequestKey + ":" + recipientUserId);
  }

  public void notifyTicketGiftAccepted(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    saveIfAbsent(
        senderUserId,
        NotificationType.TICKET_GIFT_ACCEPTED,
        "티켓 선물이 수락되었습니다",
        "보낸 티켓 선물을 받는 사용자가 수락했습니다.",
        "TICKET",
        ticket.getTicketNumber(),
        "TICKET_GIFT_ACCEPTED:" + giftRequestKey + ":" + recipientUserId);
  }

  public void notifyTicketGiftDeclined(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    saveIfAbsent(
        senderUserId,
        NotificationType.TICKET_GIFT_DECLINED,
        "티켓 선물이 거절되었습니다",
        "보낸 티켓 선물을 받는 사용자가 거절했습니다.",
        "TICKET",
        ticket.getTicketNumber(),
        "TICKET_GIFT_DECLINED:" + giftRequestKey + ":" + recipientUserId);
  }

  public void notifyTicketGiftRevoked(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    saveIfAbsent(
        recipientUserId,
        NotificationType.TICKET_GIFT_REVOKED,
        "티켓 선물이 회수되었습니다",
        "도착했던 티켓 선물을 보낸 사용자가 회수했습니다.",
        "TICKET",
        ticket.getTicketNumber(),
        "TICKET_GIFT_REVOKED:" + giftRequestKey + ":" + recipientUserId);
  }

  public void notifyTicketGiftExpired(Ticket ticket, Long senderUserId, Long recipientUserId) {
    String giftRequestKey = toGiftRequestKey(ticket);
    saveIfAbsent(
        senderUserId,
        NotificationType.TICKET_GIFT_EXPIRED,
        "티켓 선물이 만료되었습니다",
        "보낸 티켓 선물 요청이 만료되었습니다.",
        "TICKET",
        ticket.getTicketNumber(),
        "TICKET_GIFT_EXPIRED:SENDER:" + giftRequestKey + ":" + senderUserId);
    saveIfAbsent(
        recipientUserId,
        NotificationType.TICKET_GIFT_EXPIRED,
        "티켓 선물이 만료되었습니다",
        "도착했던 티켓 선물 요청이 만료되었습니다.",
        "TICKET",
        ticket.getTicketNumber(),
        "TICKET_GIFT_EXPIRED:RECIPIENT:" + giftRequestKey + ":" + recipientUserId);
  }

  public void notifyResaleOfferIssued(ResaleOffer offer) {
    saveIfAbsent(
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
        "RESALE_OFFERED:" + offer.getId());
  }

  public void notifyResaleOfferAccepted(ResaleOffer offer) {
    saveIfAbsent(
        offer.getUserId(),
        NotificationType.RESALE_OFFER_ACCEPTED,
        "취소표 offer를 수락했습니다",
        "취소표 offer를 수락했습니다. 결제를 완료하면 예매가 확정됩니다.",
        "RESALE_OFFER",
        String.valueOf(offer.getId()),
        "RESALE_OFFER_ACCEPTED:" + offer.getId());
  }

  public void notifyResaleOfferDeclined(ResaleOffer offer) {
    saveIfAbsent(
        offer.getUserId(),
        NotificationType.RESALE_OFFER_DECLINED,
        "취소표 offer를 거절했습니다",
        "취소표 offer를 거절했습니다. 해당 좌석 구매 기회는 다음 대기자에게 넘어갑니다.",
        "RESALE_OFFER",
        String.valueOf(offer.getId()),
        "RESALE_OFFER_DECLINED:" + offer.getId());
  }

  public void notifyResaleOfferExpired(ResaleOffer offer) {
    saveIfAbsent(
        offer.getUserId(),
        NotificationType.RESALE_OFFER_EXPIRED,
        "취소표 offer가 만료되었습니다",
        "취소표 offer 수락 시간이 지나 구매 기회가 만료되었습니다.",
        "RESALE_OFFER",
        String.valueOf(offer.getId()),
        "RESALE_OFFER_EXPIRED:" + offer.getId());
  }

  private void saveIfAbsent(
      Long userId,
      NotificationType type,
      String title,
      String body,
      String targetType,
      String targetId,
      String dedupeKey) {
    if (userId == null || userNotificationRepository.existsByDedupeKey(dedupeKey)) {
      return;
    }

    try {
      UserNotification notification =
          new UserNotification(
              userId, type, title, body, targetType, targetId, dedupeKey, OffsetDateTime.now());
      userNotificationRepository.save(notification);
      deliverEmail(notification);
    } catch (DataIntegrityViolationException ignored) {
      // Duplicate event delivery is safe: the dedupe key already represents the user-visible event.
    }
  }

  private void deliverEmail(UserNotification notification) {
    if (!emailProperties.isEnabled()) {
      notification.markEmailSkipped();
      return;
    }

    Optional<String> recipientEmail =
        userRepository
            .findById(notification.getUserId())
            .map(User::getEmail)
            .filter(email -> email != null && !email.isBlank());
    if (recipientEmail.isEmpty()) {
      notification.markEmailSkipped();
      return;
    }

    try {
      notificationEmailSender.send(
          new EmailNotificationMessage(
              recipientEmail.get(), toEmailSubject(notification), toEmailBody(notification)));
      notification.markEmailSent(OffsetDateTime.now());
    } catch (RuntimeException exception) {
      notification.markEmailFailed(exception.getMessage());
    }
  }

  private String toEmailBody(UserNotification notification) {
    return """
        %s

        %s

        이 메일은 %s 서비스 알림입니다.
        """
        .formatted(notification.getTitle(), notification.getBody(), emailProperties.getBrandName())
        .strip();
  }

  private String toEmailSubject(UserNotification notification) {
    String subjectPrefix = emailProperties.getSubjectPrefix();
    if (subjectPrefix == null || subjectPrefix.isBlank()) {
      return notification.getTitle();
    }
    return subjectPrefix.trim() + " " + notification.getTitle();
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

  private void validateUserId(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private UserNotificationItemResponseDto toItemResponse(UserNotification notification) {
    return new UserNotificationItemResponseDto(
        notification.getId(),
        notification.getType().name(),
        notification.getTitle(),
        notification.getBody(),
        notification.getTargetType(),
        notification.getTargetId(),
        notification.isRead(),
        notification.getReadAt(),
        notification.getCreatedAt());
  }
}
