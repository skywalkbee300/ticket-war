package com.ticketwar.notificationservice.notification.service;

import com.ticketwar.notificationservice.config.NotificationEmailProperties;
import com.ticketwar.notificationservice.notification.entity.NotificationEmailStatus;
import com.ticketwar.notificationservice.notification.entity.UserNotification;
import com.ticketwar.notificationservice.notification.preference.service.NotificationPreferenceService;
import com.ticketwar.notificationservice.notification.repository.UserNotificationRepository;
import com.ticketwar.notificationservice.user.repository.UserAccountRepository;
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
  private final UserAccountRepository userAccountRepository;
  private final NotificationEmailSender notificationEmailSender;
  private final NotificationEmailProperties emailProperties;
  private final NotificationPreferenceService notificationPreferenceService;
  private final Clock clock;

  public NotificationEmailDeliveryService(
      UserNotificationRepository userNotificationRepository,
      UserAccountRepository userAccountRepository,
      NotificationEmailSender notificationEmailSender,
      NotificationEmailProperties emailProperties,
      NotificationPreferenceService notificationPreferenceService,
      Clock clock) {
    this.userNotificationRepository = userNotificationRepository;
    this.userAccountRepository = userAccountRepository;
    this.notificationEmailSender = notificationEmailSender;
    this.emailProperties = emailProperties;
    this.notificationPreferenceService = notificationPreferenceService;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void deliver(Long notificationId) {
    if (notificationId == null) {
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
    OffsetDateTime now = OffsetDateTime.now(clock);
    List<Long> notificationIds =
        userNotificationRepository.findRetryableEmailIds(
            List.of(
                NotificationEmailStatus.PENDING,
                NotificationEmailStatus.RETRYING,
                NotificationEmailStatus.FAILED),
            now,
            PageRequest.of(0, Math.max(1, emailProperties.getRetryBatchSize())));
    notificationIds.forEach(this::deliver);
    return notificationIds.size();
  }

  @Transactional
  public boolean requestManualRetry(Long notificationId) {
    if (notificationId == null || !emailProperties.isEnabled()) {
      return false;
    }
    Optional<UserNotification> notification =
        userNotificationRepository.findByIdForEmailDelivery(notificationId);
    if (notification.isEmpty()) {
      return false;
    }
    notification.get().markEmailManualRetryRequested(OffsetDateTime.now(clock));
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
        userAccountRepository
            .findById(notification.getUserId())
            .map(user -> user.getEmail())
            .filter(email -> email != null && !email.isBlank());
    if (recipientEmail.isEmpty()) {
      notification.markEmailFailed(
          "Notification recipient contact is not synchronized.",
          OffsetDateTime.now(clock),
          Math.max(1, emailProperties.getMaxRetryCount()),
          emailProperties.getRetryDelaySeconds());
      return;
    }

    try {
      notificationEmailSender.send(
          new EmailNotificationMessage(
              recipientEmail.get(), toEmailSubject(notification), toEmailBody(notification)));
      notification.markEmailSent(OffsetDateTime.now(clock));
    } catch (RuntimeException exception) {
      notification.markEmailFailed(
          exception.getMessage(),
          OffsetDateTime.now(clock),
          Math.max(1, emailProperties.getMaxRetryCount()),
          emailProperties.getRetryDelaySeconds());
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
}
