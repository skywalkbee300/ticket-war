package com.ticketwar.backend.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.notification.config.NotificationDeliveryProperties;
import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.preference.service.NotificationPreferenceService;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class NotificationEmailDeliveryServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private UserRepository userRepository;
  @Mock private NotificationEmailSender notificationEmailSender;
  @Mock private NotificationPreferenceService notificationPreferenceService;
  @Mock private OperationalMetricsPort operationalMetricsPort;

  private NotificationEmailProperties emailProperties;
  private NotificationDeliveryProperties deliveryProperties;
  private NotificationEmailDeliveryService service;
  private Clock clock;

  @BeforeEach
  void setUp() {
    emailProperties = new NotificationEmailProperties();
    deliveryProperties = new NotificationDeliveryProperties();
    clock = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), ZoneOffset.UTC);
    service =
        new NotificationEmailDeliveryService(
            userNotificationRepository,
            userRepository,
            notificationEmailSender,
            deliveryProperties,
            emailProperties,
            notificationPreferenceService,
            operationalMetricsPort,
            clock);
    lenient().when(notificationPreferenceService.allowsEmail(any(), any())).thenReturn(true);
  }

  @Test
  void deliver_shouldSkipWhenEmailDeliveryDisabled() {
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));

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
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));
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
  void deliver_shouldSkipWhenPreferenceDisallowsEmail() {
    emailProperties.setEnabled(true);
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(notificationPreferenceService.allowsEmail(10L, NotificationType.PAYMENT_SUCCESS))
        .thenReturn(false);

    service.deliver(100L);

    assertEquals(NotificationEmailStatus.SKIPPED, notification.getEmailStatus());
    verify(userRepository, never()).findById(any());
    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void deliver_shouldMarkRetryingWithoutThrowingWhenSenderFails() {
    emailProperties.setEnabled(true);
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(userRepository.findById(10L))
        .thenReturn(Optional.of(new User("user@test.com", "encoded", Role.USER)));
    org.mockito.Mockito.doThrow(new IllegalStateException("smtp unavailable"))
        .when(notificationEmailSender)
        .send(any(EmailNotificationMessage.class));

    service.deliver(100L);

    assertEquals(NotificationEmailStatus.RETRYING, notification.getEmailStatus());
    assertEquals(1, notification.getEmailRetryCount());
    assertEquals("smtp unavailable", notification.getEmailFailureMessage());
    assertNull(notification.getEmailSentAt());
    assertEquals(
        OffsetDateTime.parse("2026-06-01T00:05:00Z"), notification.getEmailNextAttemptAt());
  }

  @Test
  void deliver_shouldReturnWhenNotificationIsMissing() {
    when(userNotificationRepository.findByIdForEmailDelivery(100L)).thenReturn(Optional.empty());

    service.deliver(100L);

    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void deliver_shouldNotSendAgainWhenAlreadySent() {
    emailProperties.setEnabled(true);
    UserNotification notification = notification();
    notification.markEmailSent(OffsetDateTime.now());
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));

    service.deliver(100L);

    verify(userRepository, never()).findById(any());
    verify(notificationEmailSender, never()).send(any());
    assertEquals(NotificationEmailStatus.SENT, notification.getEmailStatus());
  }

  @Test
  void deliver_shouldNotOverwriteFailedStatusWhenEmailDeliveryDisabled() {
    UserNotification notification = notification();
    notification.markEmailFailed(
        "smtp unavailable", OffsetDateTime.parse("2026-06-01T00:00:00Z"), 3, 300);
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));

    service.deliver(100L);

    verify(userRepository, never()).findById(any());
    verify(notificationEmailSender, never()).send(any());
    assertEquals(NotificationEmailStatus.RETRYING, notification.getEmailStatus());
    assertEquals("smtp unavailable", notification.getEmailFailureMessage());
  }

  @Test
  void deliver_shouldSwallowRepositoryException() {
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenThrow(new IllegalStateException("db down"));

    service.deliver(100L);

    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void deliver_shouldMarkPermanentlyFailedWhenRetryLimitReached() {
    emailProperties.setEnabled(true);
    emailProperties.setMaxRetryCount(1);
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(userRepository.findById(10L))
        .thenReturn(Optional.of(new User("user@test.com", "encoded", Role.USER)));
    org.mockito.Mockito.doThrow(new IllegalStateException("smtp unavailable"))
        .when(notificationEmailSender)
        .send(any(EmailNotificationMessage.class));

    service.deliver(100L);

    assertEquals(NotificationEmailStatus.PERMANENTLY_FAILED, notification.getEmailStatus());
    assertNull(notification.getEmailNextAttemptAt());
  }

  @Test
  void retryDueEmails_shouldDeliverRetryableNotifications() {
    emailProperties.setEnabled(true);
    when(userNotificationRepository.findRetryableEmailIds(
            List.of(
                NotificationEmailStatus.PENDING,
                NotificationEmailStatus.RETRYING,
                NotificationEmailStatus.FAILED),
            OffsetDateTime.parse("2026-06-01T00:00:00Z"),
            PageRequest.of(0, 50)))
        .thenReturn(List.of(100L, 101L));
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification()));
    UserNotification second = notification();
    when(userNotificationRepository.findByIdForEmailDelivery(101L)).thenReturn(Optional.of(second));

    int retryCount = service.retryDueEmails();

    assertEquals(2, retryCount);
    verify(userNotificationRepository).findByIdForEmailDelivery(100L);
    verify(userNotificationRepository).findByIdForEmailDelivery(101L);
  }

  @Test
  void retryDueEmails_shouldSkipWhenEmailDeliveryDisabled() {
    int retryCount = service.retryDueEmails();

    assertEquals(0, retryCount);
    verify(userNotificationRepository, never())
        .findRetryableEmailIds(any(), any(OffsetDateTime.class), any(PageRequest.class));
    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void deliver_shouldNoopWhenBackendLocalDeliveryDisabled() {
    deliveryProperties.setLocalProcessingEnabled(false);

    service.deliver(100L);

    verify(userNotificationRepository, never()).findByIdForEmailDelivery(any());
    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void requestManualRetry_shouldReturnFalseWhenBackendLocalDeliveryDisabled() {
    deliveryProperties.setLocalProcessingEnabled(false);
    emailProperties.setEnabled(true);

    boolean retried = service.requestManualRetry(100L);

    assertEquals(false, retried);
    verify(userNotificationRepository, never()).findByIdForEmailDelivery(any());
    verify(notificationEmailSender, never()).send(any());
  }

  @Test
  void requestManualRetry_shouldRequeueAndDeliverNotification() {
    emailProperties.setEnabled(true);
    UserNotification notification = notification();
    notification.markEmailFailed(
        "smtp unavailable", OffsetDateTime.parse("2026-06-01T00:00:00Z"), 1, 300);
    when(userNotificationRepository.findByIdForEmailDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(userRepository.findById(10L))
        .thenReturn(Optional.of(new User("user@test.com", "encoded", Role.USER)));

    boolean retried = service.requestManualRetry(100L);

    assertTrue(retried);
    assertEquals(NotificationEmailStatus.SENT, notification.getEmailStatus());
    assertNull(notification.getEmailNextAttemptAt());
  }

  @Test
  void requestManualRetry_shouldReturnFalseWhenEmailDeliveryDisabled() {
    boolean retried = service.requestManualRetry(100L);

    assertEquals(false, retried);
    verify(userNotificationRepository, never()).findByIdForEmailDelivery(any());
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
