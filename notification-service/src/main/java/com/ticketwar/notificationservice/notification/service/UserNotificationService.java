package com.ticketwar.notificationservice.notification.service;

import com.ticketwar.notificationservice.notification.entity.UserNotification;
import com.ticketwar.notificationservice.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.notificationservice.notification.repository.UserNotificationRepository;
import com.ticketwar.notificationservice.user.service.NotificationContactService;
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
  private final NotificationContactService notificationContactService;
  private final Clock clock;

  public UserNotificationService(
      UserNotificationRepository userNotificationRepository,
      NotificationEmailDeliveryService notificationEmailDeliveryService,
      NotificationSmsDeliveryService notificationSmsDeliveryService,
      NotificationContactService notificationContactService,
      Clock clock) {
    this.userNotificationRepository = userNotificationRepository;
    this.notificationEmailDeliveryService = notificationEmailDeliveryService;
    this.notificationSmsDeliveryService = notificationSmsDeliveryService;
    this.notificationContactService = notificationContactService;
    this.clock = clock;
  }

  public void createRequestedNotification(NotificationRequestPayload payload) {
    if (payload == null || payload.userId() == null || payload.dedupeKey() == null) {
      return;
    }
    if (userNotificationRepository.existsByDedupeKey(payload.dedupeKey())) {
      return;
    }
    notificationContactService.sync(
        payload.userId(),
        payload.recipientEmail(),
        payload.recipientPhoneNumber(),
        payload.recipientContactUpdatedAt());

    try {
      UserNotification notification =
          new UserNotification(
              payload.userId(),
              payload.type(),
              payload.title(),
              payload.body(),
              payload.targetType(),
              payload.targetId(),
              payload.dedupeKey(),
              OffsetDateTime.now(clock));
      userNotificationRepository.save(notification);
      scheduleDeliveryAfterCommit(notification.getId());
    } catch (DataIntegrityViolationException ignored) {
      // Duplicate event delivery is safe: dedupeKey represents the user-visible event.
    }
  }

  private void scheduleDeliveryAfterCommit(Long notificationId) {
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
}
