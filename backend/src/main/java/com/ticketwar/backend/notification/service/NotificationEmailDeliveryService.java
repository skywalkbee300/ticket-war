package com.ticketwar.backend.notification.service;

import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationEmailDeliveryService {

  private static final Logger log = LoggerFactory.getLogger(NotificationEmailDeliveryService.class);

  private final UserNotificationRepository userNotificationRepository;
  private final UserRepository userRepository;
  private final NotificationEmailSender notificationEmailSender;
  private final NotificationEmailProperties emailProperties;

  public NotificationEmailDeliveryService(
      UserNotificationRepository userNotificationRepository,
      UserRepository userRepository,
      NotificationEmailSender notificationEmailSender,
      NotificationEmailProperties emailProperties) {
    this.userNotificationRepository = userNotificationRepository;
    this.userRepository = userRepository;
    this.notificationEmailSender = notificationEmailSender;
    this.emailProperties = emailProperties;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void deliver(Long notificationId) {
    if (notificationId == null) {
      return;
    }

    try {
      userNotificationRepository.findById(notificationId).ifPresent(this::deliver);
    } catch (RuntimeException exception) {
      log.warn(
          "Email notification delivery failed after transaction commit: notificationId={}, reason={}",
          notificationId,
          exception.getMessage());
    }
  }

  private void deliver(UserNotification notification) {
    if (notification.getEmailStatus() == NotificationEmailStatus.SENT) {
      return;
    }

    if (!emailProperties.isEnabled()) {
      if (notification.getEmailStatus() != NotificationEmailStatus.FAILED) {
        notification.markEmailSkipped();
      }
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
}
