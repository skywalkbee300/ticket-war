package com.ticketwar.backend.notification.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.notification.dto.UserNotificationItemResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationListResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadAllResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationUnreadCountResponseDto;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional
public class UserNotificationService {

  private final UserNotificationRepository userNotificationRepository;
  private final NotificationEmailDeliveryService notificationEmailDeliveryService;
  private final NotificationSmsDeliveryService notificationSmsDeliveryService;
  private final Clock clock;

  public UserNotificationService(
      UserNotificationRepository userNotificationRepository,
      NotificationEmailDeliveryService notificationEmailDeliveryService,
      NotificationSmsDeliveryService notificationSmsDeliveryService,
      Clock clock) {
    this.userNotificationRepository = userNotificationRepository;
    this.notificationEmailDeliveryService = notificationEmailDeliveryService;
    this.notificationSmsDeliveryService = notificationSmsDeliveryService;
    this.clock = clock;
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
    notification.markRead(now());
    return new UserNotificationReadResponseDto(
        notification.getId(), notification.isRead(), notification.getReadAt());
  }

  @Transactional
  public UserNotificationReadAllResponseDto markAllRead(Long userId) {
    validateUserId(userId);
    OffsetDateTime readAt = now();
    var unreadNotifications = userNotificationRepository.findByUserIdAndReadFalse(userId);
    unreadNotifications.forEach(notification -> notification.markRead(readAt));
    return new UserNotificationReadAllResponseDto(unreadNotifications.size(), readAt);
  }

  public void createRequestedNotification(NotificationRequestPayload payload) {
    if (payload == null) {
      return;
    }
    saveIfAbsent(
        payload.userId(),
        payload.type(),
        payload.title(),
        payload.body(),
        payload.targetType(),
        payload.targetId(),
        payload.dedupeKey());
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
          new UserNotification(userId, type, title, body, targetType, targetId, dedupeKey, now());
      userNotificationRepository.save(notification);
      scheduleDeliveryAfterCommit(notification);
    } catch (DataIntegrityViolationException ignored) {
      // Duplicate event delivery is safe: the dedupe key already represents the user-visible event.
    }
  }

  private void scheduleDeliveryAfterCommit(UserNotification notification) {
    Long notificationId = notification.getId();
    if (notificationId == null) {
      return;
    }

    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      notificationEmailDeliveryService.deliver(notificationId);
      notificationSmsDeliveryService.deliver(notificationId);
      return;
    }

    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            notificationEmailDeliveryService.deliver(notificationId);
            notificationSmsDeliveryService.deliver(notificationId);
          }
        });
  }

  private void validateUserId(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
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
