package com.ticketwar.backend.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class NotificationSmsAdminServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private NotificationSmsDeliveryService notificationSmsDeliveryService;

  private NotificationSmsAdminService service;

  @BeforeEach
  void setUp() {
    service =
        new NotificationSmsAdminService(userNotificationRepository, notificationSmsDeliveryService);
  }

  @Test
  void getSmsFailures_shouldNormalizeSizeAndMapItems() {
    UserNotification notification = notification();
    notification.markSmsFailed(
        "sms provider down", OffsetDateTime.parse("2026-07-01T00:00:00Z"), 3, 300);
    when(userNotificationRepository.findBySmsStatuses(any(), any(PageRequest.class)))
        .thenReturn(List.of(notification));

    var response = service.getSmsFailures(1000);

    assertEquals(1, response.notifications().size());
    assertEquals("RETRYING", response.notifications().get(0).smsStatus());
    assertEquals("sms provider down", response.notifications().get(0).smsFailureMessage());
  }

  @Test
  void retry_shouldDelegateToDeliveryService() {
    when(notificationSmsDeliveryService.requestManualRetry(100L)).thenReturn(true);

    var response = service.retry(100L);

    assertTrue(response.retried());
    verify(notificationSmsDeliveryService).requestManualRetry(100L);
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
