package com.ticketwar.notificationservice.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.notificationservice.config.NotificationEmailProperties;
import com.ticketwar.notificationservice.notification.entity.NotificationEmailStatus;
import com.ticketwar.notificationservice.notification.entity.NotificationType;
import com.ticketwar.notificationservice.notification.entity.UserNotification;
import com.ticketwar.notificationservice.notification.preference.service.NotificationPreferenceService;
import com.ticketwar.notificationservice.notification.repository.UserNotificationRepository;
import com.ticketwar.notificationservice.user.repository.UserAccountRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationEmailDeliveryServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private UserAccountRepository userAccountRepository;
  @Mock private NotificationEmailSender notificationEmailSender;
  @Mock private NotificationPreferenceService notificationPreferenceService;

  @Test
  void deliver_shouldRetryWhenRecipientContactHasNotBeenProjectedYet() {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    NotificationEmailProperties properties = new NotificationEmailProperties();
    properties.setEnabled(true);
    UserNotification notification =
        new UserNotification(
            10L,
            NotificationType.PAYMENT_SUCCESS,
            "결제 완료",
            "결제가 완료되었습니다.",
            "PAYMENT",
            "pay_1",
            "payment:pay_1:success:v1",
            OffsetDateTime.now(clock));
    when(userNotificationRepository.findByIdForEmailDelivery(1L))
        .thenReturn(Optional.of(notification));
    when(notificationPreferenceService.allowsEmail(10L, NotificationType.PAYMENT_SUCCESS))
        .thenReturn(true);
    when(userAccountRepository.findById(10L)).thenReturn(Optional.empty());
    NotificationEmailDeliveryService service =
        new NotificationEmailDeliveryService(
            userNotificationRepository,
            userAccountRepository,
            notificationEmailSender,
            properties,
            notificationPreferenceService,
            clock);

    service.deliver(1L);

    assertEquals(NotificationEmailStatus.RETRYING, notification.getEmailStatus());
    assertEquals(1, notification.getEmailRetryCount());
    assertNotNull(notification.getEmailNextAttemptAt());
    verify(notificationEmailSender, never()).send(org.mockito.ArgumentMatchers.any());
  }
}
