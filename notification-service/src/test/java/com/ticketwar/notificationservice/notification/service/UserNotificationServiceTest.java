package com.ticketwar.notificationservice.notification.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.notificationservice.notification.entity.NotificationType;
import com.ticketwar.notificationservice.notification.entity.UserNotification;
import com.ticketwar.notificationservice.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.notificationservice.notification.repository.UserNotificationRepository;
import com.ticketwar.notificationservice.user.service.NotificationContactService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserNotificationServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private NotificationEmailDeliveryService notificationEmailDeliveryService;
  @Mock private NotificationSmsDeliveryService notificationSmsDeliveryService;
  @Mock private NotificationContactService notificationContactService;

  private UserNotificationService service;

  @BeforeEach
  void setUp() {
    Clock clock = Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
    service =
        new UserNotificationService(
            userNotificationRepository,
            notificationEmailDeliveryService,
            notificationSmsDeliveryService,
            notificationContactService,
            clock);
  }

  @Test
  void createRequestedNotification_shouldSaveAndDeliverWhenDedupeKeyIsNew() {
    NotificationRequestPayload payload = payload("payment:pay_1:success:v1");
    when(userNotificationRepository.existsByDedupeKey("payment:pay_1:success:v1"))
        .thenReturn(false);
    when(userNotificationRepository.save(any(UserNotification.class)))
        .thenAnswer(
            invocation -> {
              UserNotification notification = invocation.getArgument(0);
              ReflectionTestUtils.setField(notification, "id", 500L);
              return notification;
            });

    service.createRequestedNotification(payload);

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository).save(captor.capture());
    verify(notificationContactService)
        .sync(
            10L, "fan@example.com", "010-1234-5678", OffsetDateTime.parse("2026-07-01T00:00:00Z"));
    verify(notificationEmailDeliveryService).deliver(500L);
    verify(notificationSmsDeliveryService).deliver(500L);
  }

  @Test
  void createRequestedNotification_shouldSkipWhenDedupeKeyAlreadyExists() {
    NotificationRequestPayload payload = payload("payment:pay_1:success:v1");
    when(userNotificationRepository.existsByDedupeKey("payment:pay_1:success:v1")).thenReturn(true);

    service.createRequestedNotification(payload);

    verify(userNotificationRepository, never()).save(any(UserNotification.class));
    verify(notificationContactService, never()).sync(any(), any(), any(), any());
    verify(notificationEmailDeliveryService, never()).deliver(any());
    verify(notificationSmsDeliveryService, never()).deliver(any());
  }

  private NotificationRequestPayload payload(String dedupeKey) {
    return new NotificationRequestPayload(
        10L,
        NotificationType.PAYMENT_SUCCESS,
        "결제가 완료되었습니다",
        "결제가 완료되었습니다.",
        "PAYMENT",
        "pay_1",
        dedupeKey,
        "fan@example.com",
        "010-1234-5678",
        OffsetDateTime.parse("2026-07-01T00:00:00Z"));
  }
}
