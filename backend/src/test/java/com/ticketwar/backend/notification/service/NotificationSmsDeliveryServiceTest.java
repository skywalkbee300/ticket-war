package com.ticketwar.backend.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.notification.config.NotificationDeliveryProperties;
import com.ticketwar.backend.notification.config.NotificationSmsProperties;
import com.ticketwar.backend.notification.entity.NotificationSmsStatus;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.preference.service.NotificationPreferenceService;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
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
class NotificationSmsDeliveryServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private NotificationSmsSender notificationSmsSender;
  @Mock private NotificationPreferenceService notificationPreferenceService;
  @Mock private OperationalMetricsPort operationalMetricsPort;

  private NotificationSmsProperties smsProperties;
  private NotificationDeliveryProperties deliveryProperties;
  private NotificationSmsDeliveryService service;

  @BeforeEach
  void setUp() {
    smsProperties = new NotificationSmsProperties();
    deliveryProperties = new NotificationDeliveryProperties();
    service =
        new NotificationSmsDeliveryService(
            userNotificationRepository,
            notificationSmsSender,
            deliveryProperties,
            smsProperties,
            notificationPreferenceService,
            operationalMetricsPort,
            Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void deliver_shouldSkipPendingNotificationWhenSmsDisabled() {
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForSmsDelivery(100L))
        .thenReturn(Optional.of(notification));

    service.deliver(100L);

    assertEquals(NotificationSmsStatus.SKIPPED, notification.getSmsStatus());
    verify(notificationSmsSender, never()).send(any());
  }

  @Test
  void deliver_shouldSendSmsWhenEnabledAndPreferenceAllows() {
    smsProperties.setEnabled(true);
    smsProperties.setBrandName("Ticket War");
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForSmsDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(notificationPreferenceService.allowsSms(10L, NotificationType.PAYMENT_SUCCESS))
        .thenReturn(true);
    when(notificationPreferenceService.getSmsPhoneNumber(10L)).thenReturn("01012345678");

    service.deliver(100L);

    ArgumentCaptor<SmsNotificationMessage> messageCaptor =
        ArgumentCaptor.forClass(SmsNotificationMessage.class);
    verify(notificationSmsSender).send(messageCaptor.capture());
    assertEquals("01012345678", messageCaptor.getValue().to());
    assertTrue(messageCaptor.getValue().body().contains("[Ticket War]"));
    assertEquals(NotificationSmsStatus.SENT, notification.getSmsStatus());
    assertEquals(OffsetDateTime.parse("2026-07-01T00:00:00Z"), notification.getSmsSentAt());
  }

  @Test
  void deliver_shouldSkipWhenPreferenceDisallowsSms() {
    smsProperties.setEnabled(true);
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForSmsDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(notificationPreferenceService.allowsSms(10L, NotificationType.PAYMENT_SUCCESS))
        .thenReturn(false);

    service.deliver(100L);

    assertEquals(NotificationSmsStatus.SKIPPED, notification.getSmsStatus());
    verify(notificationSmsSender, never()).send(any());
  }

  @Test
  void deliver_shouldMarkRetryingWhenSenderFails() {
    smsProperties.setEnabled(true);
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForSmsDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(notificationPreferenceService.allowsSms(10L, NotificationType.PAYMENT_SUCCESS))
        .thenReturn(true);
    when(notificationPreferenceService.getSmsPhoneNumber(10L)).thenReturn("01012345678");
    org.mockito.Mockito.doThrow(new IllegalStateException("sms provider down"))
        .when(notificationSmsSender)
        .send(any(SmsNotificationMessage.class));

    service.deliver(100L);

    assertEquals(NotificationSmsStatus.RETRYING, notification.getSmsStatus());
    assertEquals(1, notification.getSmsRetryCount());
    assertEquals("sms provider down", notification.getSmsFailureMessage());
    assertNull(notification.getSmsSentAt());
    assertEquals(OffsetDateTime.parse("2026-07-01T00:05:00Z"), notification.getSmsNextAttemptAt());
  }

  @Test
  void retryDueSms_shouldDeliverRetryableNotifications() {
    smsProperties.setEnabled(true);
    when(userNotificationRepository.findRetryableSmsIds(
            List.of(
                NotificationSmsStatus.PENDING,
                NotificationSmsStatus.RETRYING,
                NotificationSmsStatus.FAILED),
            OffsetDateTime.parse("2026-07-01T00:00:00Z"),
            PageRequest.of(0, 50)))
        .thenReturn(List.of(100L));
    UserNotification notification = notification();
    when(userNotificationRepository.findByIdForSmsDelivery(100L))
        .thenReturn(Optional.of(notification));
    when(notificationPreferenceService.allowsSms(10L, NotificationType.PAYMENT_SUCCESS))
        .thenReturn(true);
    when(notificationPreferenceService.getSmsPhoneNumber(10L)).thenReturn("01012345678");

    int retryCount = service.retryDueSms();

    assertEquals(1, retryCount);
    assertEquals(NotificationSmsStatus.SENT, notification.getSmsStatus());
  }

  @Test
  void requestManualRetry_shouldReturnFalseWhenSmsDisabled() {
    boolean retried = service.requestManualRetry(100L);

    assertEquals(false, retried);
    verify(userNotificationRepository, never()).findByIdForSmsDelivery(any());
  }

  @Test
  void deliver_shouldNoopWhenBackendLocalDeliveryDisabled() {
    deliveryProperties.setLocalProcessingEnabled(false);

    service.deliver(100L);

    verify(userNotificationRepository, never()).findByIdForSmsDelivery(any());
    verify(notificationSmsSender, never()).send(any());
  }

  @Test
  void requestManualRetry_shouldReturnFalseWhenBackendLocalDeliveryDisabled() {
    deliveryProperties.setLocalProcessingEnabled(false);
    smsProperties.setEnabled(true);

    boolean retried = service.requestManualRetry(100L);

    assertEquals(false, retried);
    verify(userNotificationRepository, never()).findByIdForSmsDelivery(any());
    verify(notificationSmsSender, never()).send(any());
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
        OffsetDateTime.parse("2026-07-01T00:00:00Z"));
  }
}
