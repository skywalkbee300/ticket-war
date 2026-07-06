package com.ticketwar.backend.notification.service;

import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.notification.config.NotificationDeliveryProperties;
import com.ticketwar.backend.notification.config.NotificationSmsProperties;
import com.ticketwar.backend.notification.entity.NotificationSmsStatus;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.preference.service.NotificationPreferenceService;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationSmsDeliveryService {

  private static final Logger log = LoggerFactory.getLogger(NotificationSmsDeliveryService.class);

  private final UserNotificationRepository userNotificationRepository;
  private final NotificationSmsSender notificationSmsSender;
  private final NotificationDeliveryProperties deliveryProperties;
  private final NotificationSmsProperties smsProperties;
  private final NotificationPreferenceService notificationPreferenceService;
  private final OperationalMetricsPort operationalMetricsPort;
  private final Clock clock;

  public NotificationSmsDeliveryService(
      UserNotificationRepository userNotificationRepository,
      NotificationSmsSender notificationSmsSender,
      NotificationDeliveryProperties deliveryProperties,
      NotificationSmsProperties smsProperties,
      NotificationPreferenceService notificationPreferenceService,
      OperationalMetricsPort operationalMetricsPort,
      Clock clock) {
    this.userNotificationRepository = userNotificationRepository;
    this.notificationSmsSender = notificationSmsSender;
    this.deliveryProperties = deliveryProperties;
    this.smsProperties = smsProperties;
    this.notificationPreferenceService = notificationPreferenceService;
    this.operationalMetricsPort = operationalMetricsPort;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void deliver(Long notificationId) {
    if (notificationId == null) {
      return;
    }
    if (!deliveryProperties.isLocalProcessingEnabled()) {
      return;
    }

    try {
      userNotificationRepository.findByIdForSmsDelivery(notificationId).ifPresent(this::deliver);
    } catch (RuntimeException exception) {
      log.warn(
          "SMS notification delivery failed after transaction commit: notificationId={}, reason={}",
          notificationId,
          exception.getMessage());
    }
  }

  @Transactional
  public int retryDueSms() {
    if (!smsProperties.isEnabled()) {
      return 0;
    }
    if (!deliveryProperties.isLocalProcessingEnabled()) {
      return 0;
    }

    OffsetDateTime now = now();
    List<Long> notificationIds =
        userNotificationRepository.findRetryableSmsIds(
            List.of(
                NotificationSmsStatus.PENDING,
                NotificationSmsStatus.RETRYING,
                NotificationSmsStatus.FAILED),
            now,
            PageRequest.of(0, Math.max(1, smsProperties.getRetryBatchSize())));
    notificationIds.forEach(ignored -> operationalMetricsPort.notificationRetried("sms"));
    notificationIds.forEach(this::deliver);
    return notificationIds.size();
  }

  @Transactional
  public boolean requestManualRetry(Long notificationId) {
    if (notificationId == null || !smsProperties.isEnabled()) {
      return false;
    }
    if (!deliveryProperties.isLocalProcessingEnabled()) {
      return false;
    }

    Optional<UserNotification> notification =
        userNotificationRepository.findByIdForSmsDelivery(notificationId);
    if (notification.isEmpty()) {
      return false;
    }
    notification.get().markSmsManualRetryRequested(now());
    deliver(notificationId);
    return true;
  }

  private void deliver(UserNotification notification) {
    if (!isDeliverable(notification)) {
      return;
    }

    if (!smsProperties.isEnabled()) {
      if (notification.getSmsStatus() == NotificationSmsStatus.PENDING) {
        notification.markSmsSkipped();
      }
      return;
    }

    if (!notificationPreferenceService.allowsSms(
        notification.getUserId(), notification.getType())) {
      notification.markSmsSkipped();
      return;
    }

    String phoneNumber = notificationPreferenceService.getSmsPhoneNumber(notification.getUserId());
    if (phoneNumber == null || phoneNumber.isBlank()) {
      notification.markSmsSkipped();
      return;
    }

    try {
      notificationSmsSender.send(new SmsNotificationMessage(phoneNumber, toSmsBody(notification)));
      notification.markSmsSent(now());
    } catch (RuntimeException exception) {
      notification.markSmsFailed(
          exception.getMessage(),
          now(),
          Math.max(1, smsProperties.getMaxRetryCount()),
          smsProperties.getRetryDelaySeconds());
      operationalMetricsPort.notificationFailed("sms");
    }
  }

  private boolean isDeliverable(UserNotification notification) {
    return notification.getSmsStatus() == NotificationSmsStatus.PENDING
        || notification.getSmsStatus() == NotificationSmsStatus.RETRYING
        || notification.getSmsStatus() == NotificationSmsStatus.FAILED;
  }

  private String toSmsBody(UserNotification notification) {
    String body =
        "[%s] %s - %s"
            .formatted(
                smsProperties.getBrandName(), notification.getTitle(), notification.getBody());
    if (body.length() <= 300) {
      return body;
    }
    return body.substring(0, 297) + "...";
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
