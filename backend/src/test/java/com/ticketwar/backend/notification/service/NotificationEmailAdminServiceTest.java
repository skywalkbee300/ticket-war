package com.ticketwar.backend.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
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
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class NotificationEmailAdminServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private NotificationEmailDeliveryService notificationEmailDeliveryService;

  private NotificationEmailAdminService service;

  @BeforeEach
  void setUp() {
    service =
        new NotificationEmailAdminService(
            userNotificationRepository, notificationEmailDeliveryService);
  }

  @Test
  void getEmailFailures_shouldReturnFailureItems() {
    UserNotification notification = notification();
    notification.markEmailFailed(
        "smtp unavailable", OffsetDateTime.parse("2026-06-01T00:00:00Z"), 3, 300);
    ReflectionTestUtils.setField(notification, "id", 100L);
    when(userNotificationRepository.findByEmailStatuses(
            List.of(
                NotificationEmailStatus.FAILED,
                NotificationEmailStatus.RETRYING,
                NotificationEmailStatus.PERMANENTLY_FAILED),
            PageRequest.of(0, 20)))
        .thenReturn(List.of(notification));

    var response = service.getEmailFailures(20);

    assertEquals(1, response.notifications().size());
    assertEquals(100L, response.notifications().get(0).notificationId());
    assertEquals("RETRYING", response.notifications().get(0).emailStatus());
    assertEquals("smtp unavailable", response.notifications().get(0).emailFailureMessage());
  }

  @Test
  void retry_shouldDelegateManualRetry() {
    when(notificationEmailDeliveryService.requestManualRetry(100L)).thenReturn(true);

    var response = service.retry(100L);

    assertTrue(response.retried());
    verify(notificationEmailDeliveryService).requestManualRetry(100L);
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
        OffsetDateTime.parse("2026-06-01T00:00:00Z"));
  }
}
