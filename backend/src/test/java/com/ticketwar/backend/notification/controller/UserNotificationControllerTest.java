package com.ticketwar.backend.notification.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.notification.dto.UserNotificationItemResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationListResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadAllResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationUnreadCountResponseDto;
import com.ticketwar.backend.notification.preference.service.NotificationPreferenceService;
import com.ticketwar.backend.notification.service.UserNotificationService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class UserNotificationControllerTest {

  @Mock private UserNotificationService userNotificationService;
  @Mock private NotificationPreferenceService notificationPreferenceService;

  private UserNotificationController controller;

  @BeforeEach
  void setUp() {
    controller =
        new UserNotificationController(userNotificationService, notificationPreferenceService);
  }

  @Test
  void getMyNotifications_shouldDelegateToService() {
    Long userId = 10L;
    UserNotificationListResponseDto serviceResponse =
        new UserNotificationListResponseDto(
            List.of(
                new UserNotificationItemResponseDto(
                    100L,
                    "PAYMENT_SUCCESS",
                    "결제 완료",
                    "결제가 완료되었습니다.",
                    "PAYMENT",
                    "pay_1",
                    false,
                    null,
                    OffsetDateTime.parse("2026-06-10T18:00:00+09:00"))));
    when(userNotificationService.getMyNotifications(userId)).thenReturn(serviceResponse);

    ResponseEntity<UserNotificationListResponseDto> response =
        controller.getMyNotifications(userId);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(1, response.getBody().notifications().size());
    verify(userNotificationService).getMyNotifications(userId);
  }

  @Test
  void markRead_shouldDelegateToService() {
    Long userId = 10L;
    Long notificationId = 100L;
    OffsetDateTime readAt = OffsetDateTime.parse("2026-06-10T18:05:00+09:00");
    when(userNotificationService.markRead(userId, notificationId))
        .thenReturn(new UserNotificationReadResponseDto(notificationId, true, readAt));

    ResponseEntity<UserNotificationReadResponseDto> response =
        controller.markRead(userId, notificationId);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(true, response.getBody().read());
    verify(userNotificationService).markRead(userId, notificationId);
  }

  @Test
  void getUnreadCount_shouldDelegateToService() {
    Long userId = 10L;
    when(userNotificationService.getUnreadCount(userId))
        .thenReturn(new UserNotificationUnreadCountResponseDto(3L));

    ResponseEntity<UserNotificationUnreadCountResponseDto> response =
        controller.getUnreadCount(userId);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(3L, response.getBody().unreadCount());
    verify(userNotificationService).getUnreadCount(userId);
  }

  @Test
  void markAllRead_shouldDelegateToService() {
    Long userId = 10L;
    OffsetDateTime readAt = OffsetDateTime.parse("2026-06-10T18:05:00+09:00");
    when(userNotificationService.markAllRead(userId))
        .thenReturn(new UserNotificationReadAllResponseDto(2, readAt));

    ResponseEntity<UserNotificationReadAllResponseDto> response = controller.markAllRead(userId);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(2, response.getBody().updatedCount());
    verify(userNotificationService).markAllRead(userId);
  }
}
