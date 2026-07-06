package com.ticketwar.backend.notification.service;

import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.notification.config.NotificationDeliveryProperties;
import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.preference.service.NotificationPreferenceService;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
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
public class NotificationEmailDeliveryService {

  private static final Logger log = LoggerFactory.getLogger(NotificationEmailDeliveryService.class);

  private final UserNotificationRepository userNotificationRepository;
  private final UserRepository userRepository;
  private final NotificationEmailSender notificationEmailSender;
  private final NotificationDeliveryProperties deliveryProperties;
  private final NotificationEmailProperties emailProperties;
  private final NotificationPreferenceService notificationPreferenceService;
  private final OperationalMetricsPort operationalMetricsPort;
  private final Clock clock;

  public NotificationEmailDeliveryService(
      UserNotificationRepository userNotificationRepository,
      UserRepository userRepository,
      NotificationEmailSender notificationEmailSender,
      NotificationDeliveryProperties deliveryProperties,
      NotificationEmailProperties emailProperties,
      NotificationPreferenceService notificationPreferenceService,
      OperationalMetricsPort operationalMetricsPort,
      Clock clock) {
    this.userNotificationRepository = userNotificationRepository;
    this.userRepository = userRepository;
    this.notificationEmailSender = notificationEmailSender;
    this.deliveryProperties = deliveryProperties;
    this.emailProperties = emailProperties;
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
      userNotificationRepository.findByIdForEmailDelivery(notificationId).ifPresent(this::deliver);
    } catch (RuntimeException exception) {
      log.warn(
          "Email notification delivery failed after transaction commit: notificationId={}, reason={}",
          notificationId,
          exception.getMessage());
    }
  }

  @Transactional
  public int retryDueEmails() {
    if (!emailProperties.isEnabled()) {
      return 0;
    }
    if (!deliveryProperties.isLocalProcessingEnabled()) {
      return 0;
    }

    OffsetDateTime now = now();
    List<Long> notificationIds =
        userNotificationRepository.findRetryableEmailIds(
            List.of(
                NotificationEmailStatus.PENDING,
                NotificationEmailStatus.RETRYING,
                NotificationEmailStatus.FAILED),
            now,
            PageRequest.of(0, Math.max(1, emailProperties.getRetryBatchSize())));
    notificationIds.forEach(ignored -> operationalMetricsPort.notificationRetried("email"));
    notificationIds.forEach(this::deliver);
    return notificationIds.size();
  }

  @Transactional
  public boolean requestManualRetry(Long notificationId) {
    if (notificationId == null) {
      return false;
    }
    if (!deliveryProperties.isLocalProcessingEnabled()) {
      return false;
    }
    if (!emailProperties.isEnabled()) {
      return false;
    }

    Optional<UserNotification> notification =
        userNotificationRepository.findByIdForEmailDelivery(notificationId);
    if (notification.isEmpty()) {
      return false;
    }
    notification.get().markEmailManualRetryRequested(now());
    deliver(notificationId);
    return true;
  }

  private void deliver(UserNotification notification) {
    if (!isDeliverable(notification)) {
      return;
    }

    if (!emailProperties.isEnabled()) {
      if (notification.getEmailStatus() == NotificationEmailStatus.PENDING) {
        notification.markEmailSkipped();
      }
      return;
    }

    if (!notificationPreferenceService.allowsEmail(
        notification.getUserId(), notification.getType())) {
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
      notification.markEmailSent(now());
    } catch (RuntimeException exception) {
      notification.markEmailFailed(
          exception.getMessage(),
          now(),
          Math.max(1, emailProperties.getMaxRetryCount()),
          emailProperties.getRetryDelaySeconds());
      operationalMetricsPort.notificationFailed("email");
    }
  }

  private boolean isDeliverable(UserNotification notification) {
    return notification.getEmailStatus() == NotificationEmailStatus.PENDING
        || notification.getEmailStatus() == NotificationEmailStatus.RETRYING
        || notification.getEmailStatus() == NotificationEmailStatus.FAILED;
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

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
