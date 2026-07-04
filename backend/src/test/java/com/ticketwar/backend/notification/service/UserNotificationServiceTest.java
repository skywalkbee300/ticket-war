package com.ticketwar.backend.notification.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class UserNotificationServiceTest {

  @Mock private UserNotificationRepository userNotificationRepository;
  @Mock private NotificationEmailDeliveryService notificationEmailDeliveryService;
  @Mock private NotificationSmsDeliveryService notificationSmsDeliveryService;

  private UserNotificationService service;
  private Clock clock;

  @BeforeEach
  void setUp() {
    clock = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), ZoneOffset.UTC);
    service =
        new UserNotificationService(
            userNotificationRepository,
            notificationEmailDeliveryService,
            notificationSmsDeliveryService,
            clock);
  }

  @Test
  void createRequestedNotification_shouldSaveUserNotification() {
    NotificationRequestPayload payload = paymentSuccessPayload();
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);

    service.createRequestedNotification(payload);

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository).save(captor.capture());
    assertEquals(10L, captor.getValue().getUserId());
    assertEquals(NotificationType.PAYMENT_SUCCESS, captor.getValue().getType());
    assertEquals("PAYMENT", captor.getValue().getTargetType());
    assertEquals("pay_1", captor.getValue().getTargetId());
    assertFalse(captor.getValue().isRead());
    assertEquals(NotificationEmailStatus.PENDING, captor.getValue().getEmailStatus());
    assertEquals(OffsetDateTime.parse("2026-06-01T00:00:00Z"), captor.getValue().getCreatedAt());
  }

  @Test
  void createRequestedNotification_shouldIgnoreDuplicateDedupeKey() {
    NotificationRequestPayload payload = paymentSuccessPayload();
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(true);

    service.createRequestedNotification(payload);

    verify(userNotificationRepository, never()).save(any(UserNotification.class));
  }

  @Test
  void createRequestedNotification_shouldIgnoreConcurrentDuplicateDedupeKey() {
    NotificationRequestPayload payload = paymentSuccessPayload();
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);
    when(userNotificationRepository.save(any(UserNotification.class)))
        .thenThrow(new DataIntegrityViolationException("duplicate"));

    assertDoesNotThrow(() -> service.createRequestedNotification(payload));

    verify(userNotificationRepository).save(any(UserNotification.class));
  }

  @Test
  void createRequestedNotification_shouldScheduleDeliveryAfterCommit() {
    NotificationRequestPayload payload = paymentSuccessPayload();
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);
    when(userNotificationRepository.save(any(UserNotification.class)))
        .thenAnswer(
            invocation -> {
              UserNotification notification = invocation.getArgument(0);
              ReflectionTestUtils.setField(notification, "id", 700L);
              return notification;
            });

    TransactionSynchronizationManager.initSynchronization();
    try {
      service.createRequestedNotification(payload);

      verify(notificationEmailDeliveryService, never()).deliver(anyLong());
      verify(notificationSmsDeliveryService, never()).deliver(anyLong());
      TransactionSynchronizationManager.getSynchronizations().stream()
          .forEach(TransactionSynchronization::afterCommit);
      verify(notificationEmailDeliveryService).deliver(700L);
      verify(notificationSmsDeliveryService).deliver(700L);
    } finally {
      TransactionSynchronizationManager.clearSynchronization();
    }
  }

  @Test
  void createRequestedNotification_shouldDeliverImmediatelyWhenSynchronizationIsNotActive() {
    NotificationRequestPayload payload = paymentSuccessPayload();
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);
    when(userNotificationRepository.save(any(UserNotification.class)))
        .thenAnswer(
            invocation -> {
              UserNotification notification = invocation.getArgument(0);
              ReflectionTestUtils.setField(notification, "id", 701L);
              return notification;
            });

    service.createRequestedNotification(payload);

    verify(notificationEmailDeliveryService).deliver(701L);
    verify(notificationSmsDeliveryService).deliver(701L);
  }

  @Test
  void getMyNotifications_shouldReturnMappedItems() {
    UserNotification notification =
        new UserNotification(
            10L,
            NotificationType.REFUND_COMPLETED,
            "환불 완료",
            "환불 처리가 완료되었습니다.",
            "PAYMENT",
            "pay_1",
            "REFUND_COMPLETED:pay_1",
            OffsetDateTime.parse("2026-06-10T18:00:00+09:00"));
    ReflectionTestUtils.setField(notification, "id", 100L);
    when(userNotificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(10L))
        .thenReturn(List.of(notification));

    var response = service.getMyNotifications(10L);

    assertEquals(1, response.notifications().size());
    assertEquals(100L, response.notifications().get(0).notificationId());
    assertEquals("REFUND_COMPLETED", response.notifications().get(0).type());
  }

  @Test
  void getUnreadCount_shouldReturnUnreadCount() {
    when(userNotificationRepository.countByUserIdAndReadFalse(10L)).thenReturn(3L);

    var response = service.getUnreadCount(10L);

    assertEquals(3L, response.unreadCount());
  }

  @Test
  void getMyNotifications_shouldThrowWhenUserIdMissing() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getMyNotifications(null));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  @Test
  void markRead_shouldMarkNotificationAsRead() {
    UserNotification notification =
        new UserNotification(
            10L,
            NotificationType.PAYMENT_SUCCESS,
            "결제 완료",
            "결제가 완료되었습니다.",
            "PAYMENT",
            "pay_1",
            "PAYMENT_SUCCESS:pay_1",
            OffsetDateTime.now());
    ReflectionTestUtils.setField(notification, "id", 100L);
    when(userNotificationRepository.findByIdAndUserId(100L, 10L))
        .thenReturn(Optional.of(notification));

    var response = service.markRead(10L, 100L);

    assertEquals(100L, response.notificationId());
    assertTrue(response.read());
    assertTrue(notification.isRead());
  }

  @Test
  void markAllRead_shouldMarkUnreadNotificationsAsRead() {
    UserNotification first =
        new UserNotification(
            10L,
            NotificationType.PAYMENT_SUCCESS,
            "결제 완료",
            "결제가 완료되었습니다.",
            "PAYMENT",
            "pay_1",
            "PAYMENT_SUCCESS:pay_1",
            OffsetDateTime.now());
    UserNotification second =
        new UserNotification(
            10L,
            NotificationType.GAME_POSTPONED,
            "경기 연기",
            "경기 일정이 변경되었습니다.",
            "GAME",
            "1",
            "GAME_POSTPONED:1:10:2026-06-03T18:30:00+09:00",
            OffsetDateTime.now());
    when(userNotificationRepository.findByUserIdAndReadFalse(10L))
        .thenReturn(List.of(first, second));

    var response = service.markAllRead(10L);

    assertEquals(2, response.updatedCount());
    assertTrue(first.isRead());
    assertTrue(second.isRead());
  }

  @Test
  void markRead_shouldThrowWhenNotificationNotFound() {
    when(userNotificationRepository.findByIdAndUserId(100L, 10L)).thenReturn(Optional.empty());

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.markRead(10L, 100L));

    assertEquals(CommonErrorCode.NOT_FOUND, exception.getErrorCode());
  }

  @Test
  void markRead_shouldThrowWhenUserIdMissing() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.markRead(null, 100L));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  private NotificationRequestPayload paymentSuccessPayload() {
    return new NotificationRequestPayload(
        10L,
        NotificationType.PAYMENT_SUCCESS,
        "결제가 완료되었습니다",
        "결제가 완료되었습니다.",
        "PAYMENT",
        "pay_1",
        "PAYMENT_SUCCESS:pay_1");
  }
}
