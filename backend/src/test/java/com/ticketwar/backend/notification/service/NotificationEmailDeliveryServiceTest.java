package com.ticketwar.backend.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationEmailDeliveryServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private UserRepository userRepository;
  @Mock private NotificationEmailSender notificationEmailSender;

  private NotificationEmailProperties emailProperties;
  private NotificationEmailDeliveryService service;

  @BeforeEach
  void setUp() {
    emailProperties = new NotificationEmailProperties();
    service =
        new NotificationEmailDeliveryService(
            userNotificationRepository, userRepository, notificationEmailSender, emailProperties);
  }

  @Test
  void deliver_shouldSkipWhenEmailDeliveryDisabled() {
    UserNotification notification = notification();
    when(userNotificationRepository.findById(100L)).thenReturn(Optional.of(notification));

    service.deliver(100L);

    assertEquals(NotificationEmailStatus.SKIPPED, notification.getEmailStatus());
    verify(userRepository, never()).findById(any());
    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void deliver_shouldSendEmailAndMarkSent() {
    emailProperties.setEnabled(true);
    emailProperties.setSubjectPrefix("[TW]");
    UserNotification notification = notification();
    when(userNotificationRepository.findById(100L)).thenReturn(Optional.of(notification));
    when(userRepository.findById(10L))
        .thenReturn(Optional.of(new User("user@test.com", "encoded", Role.USER)));

    service.deliver(100L);

    ArgumentCaptor<EmailNotificationMessage> messageCaptor =
        ArgumentCaptor.forClass(EmailNotificationMessage.class);
    verify(notificationEmailSender).send(messageCaptor.capture());
    assertEquals(NotificationEmailStatus.SENT, notification.getEmailStatus());
    assertEquals("user@test.com", messageCaptor.getValue().to());
    assertEquals("[TW] 결제가 완료되었습니다", messageCaptor.getValue().subject());
    assertTrue(messageCaptor.getValue().body().contains("Ticket War 서비스 알림"));
  }

  @Test
  void deliver_shouldMarkFailedWithoutThrowingWhenSenderFails() {
    emailProperties.setEnabled(true);
    UserNotification notification = notification();
    when(userNotificationRepository.findById(100L)).thenReturn(Optional.of(notification));
    when(userRepository.findById(10L))
        .thenReturn(Optional.of(new User("user@test.com", "encoded", Role.USER)));
    org.mockito.Mockito.doThrow(new IllegalStateException("smtp unavailable"))
        .when(notificationEmailSender)
        .send(any(EmailNotificationMessage.class));

    service.deliver(100L);

    assertEquals(NotificationEmailStatus.FAILED, notification.getEmailStatus());
    assertEquals("smtp unavailable", notification.getEmailFailureMessage());
    assertNull(notification.getEmailSentAt());
  }

  @Test
  void deliver_shouldReturnWhenNotificationIsMissing() {
    when(userNotificationRepository.findById(100L)).thenReturn(Optional.empty());

    service.deliver(100L);

    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void deliver_shouldNotSendAgainWhenAlreadySent() {
    emailProperties.setEnabled(true);
    UserNotification notification = notification();
    notification.markEmailSent(OffsetDateTime.now());
    when(userNotificationRepository.findById(100L)).thenReturn(Optional.of(notification));

    service.deliver(100L);

    verify(userRepository, never()).findById(any());
    verify(notificationEmailSender, never()).send(any());
    assertEquals(NotificationEmailStatus.SENT, notification.getEmailStatus());
  }

  @Test
  void deliver_shouldNotOverwriteFailedStatusWhenEmailDeliveryDisabled() {
    UserNotification notification = notification();
    notification.markEmailFailed("smtp unavailable");
    when(userNotificationRepository.findById(100L)).thenReturn(Optional.of(notification));

    service.deliver(100L);

    verify(userRepository, never()).findById(any());
    verify(notificationEmailSender, never()).send(any());
    assertEquals(NotificationEmailStatus.FAILED, notification.getEmailStatus());
    assertEquals("smtp unavailable", notification.getEmailFailureMessage());
  }

  @Test
  void deliver_shouldSwallowRepositoryException() {
    when(userNotificationRepository.findById(100L)).thenThrow(new IllegalStateException("db down"));

    service.deliver(100L);

    verify(notificationEmailSender, never()).send(any());
  }

  private UserNotification notification() {
    return new UserNotification(
        10L,
        NotificationType.PAYMENT_SUCCESS,
        "결제가 완료되었습니다",
        "결제가 완료되었습니다.",
        "PAYMENT",
        "pay_1",
        "PAYMENT_SUCCESS:pay_1",
        OffsetDateTime.now());
  }
}
