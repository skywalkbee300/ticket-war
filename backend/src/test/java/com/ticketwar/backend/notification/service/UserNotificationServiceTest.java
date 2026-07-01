package com.ticketwar.backend.notification.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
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

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketStatus;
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
  void notifyPaymentSuccess_shouldSaveUserNotification() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);

    service.notifyPaymentSuccess(payment);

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
  void notifyPaymentSuccess_shouldIgnoreDuplicateDedupeKey() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(true);

    service.notifyPaymentSuccess(payment);

    verify(userNotificationRepository, never()).save(any(UserNotification.class));
  }

  @Test
  void notifyPaymentCancelled_shouldSaveCancellationNotification() {
    Payment payment = paymentFixture(PaymentStatus.CANCELLED);
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_CANCELLED:pay_1")).thenReturn(false);

    service.notifyPaymentCancelled(payment, "사용자 취소");

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository).save(captor.capture());
    assertEquals(NotificationType.PAYMENT_CANCELLED, captor.getValue().getType());
    assertTrue(captor.getValue().getBody().contains("사용자 취소"));
    assertEquals("PAYMENT_CANCELLED:pay_1", captor.getValue().getDedupeKey());
  }

  @Test
  void notifyRefundCompleted_shouldSaveRefundNotificationWithoutReasonSuffix() {
    Payment payment = paymentFixture(PaymentStatus.CANCELLED);
    when(userNotificationRepository.existsByDedupeKey("REFUND_COMPLETED:pay_1")).thenReturn(false);

    service.notifyRefundCompleted(payment, " ");

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository).save(captor.capture());
    assertEquals(NotificationType.REFUND_COMPLETED, captor.getValue().getType());
    assertFalse(captor.getValue().getBody().contains("사유:"));
    assertEquals("REFUND_COMPLETED:pay_1", captor.getValue().getDedupeKey());
  }

  @Test
  void notifyGameCanceled_shouldSaveNotificationsForUniqueUsers() {
    Game game = game(1L);
    game.cancel("우천 취소");
    when(userNotificationRepository.existsByDedupeKey(any())).thenReturn(false);

    service.notifyGameCanceled(game, java.util.Arrays.asList(10L, null, 10L, 11L), "우천 취소");

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository, org.mockito.Mockito.times(2)).save(captor.capture());
    assertEquals(
        List.of(NotificationType.GAME_CANCELED, NotificationType.GAME_CANCELED),
        captor.getAllValues().stream().map(UserNotification::getType).toList());
    assertEquals(
        List.of(10L, 11L),
        captor.getAllValues().stream().map(UserNotification::getUserId).toList());
  }

  @Test
  void notifyGamePostponed_shouldDedupeDuplicatedUsers() {
    Game game = game(1L);
    game.postpone(OffsetDateTime.parse("2026-06-03T18:30:00+09:00"), "우천 연기");
    when(userNotificationRepository.existsByDedupeKey(any())).thenReturn(false);

    service.notifyGamePostponed(game, List.of(10L, 10L, 11L), "우천 연기");

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository, org.mockito.Mockito.times(2)).save(captor.capture());
    assertEquals(
        List.of(10L, 11L),
        captor.getAllValues().stream().map(UserNotification::getUserId).toList());
  }

  @Test
  void notifyTicketIssued_shouldSaveTicketNotification() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
    Ticket ticket =
        com.ticketwar.backend.support.DomainFixtures.ticket(
            900L,
            payment.getReservation(),
            payment,
            "tk_issued_1",
            "nonce-issued-1",
            TicketStatus.ISSUED);
    when(userNotificationRepository.existsByDedupeKey("TICKET_ISSUED:pay_1")).thenReturn(false);

    service.notifyTicketIssued(payment, ticket);

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository).save(captor.capture());
    assertEquals(NotificationType.TICKET_ISSUED, captor.getValue().getType());
    assertEquals("TICKET", captor.getValue().getTargetType());
    assertEquals("tk_issued_1", captor.getValue().getTargetId());
    assertEquals("TICKET_ISSUED:pay_1", captor.getValue().getDedupeKey());
  }

  @Test
  void notifyTicketIssued_shouldIgnoreConcurrentDuplicateDedupeKey() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
    Ticket ticket =
        com.ticketwar.backend.support.DomainFixtures.ticket(
            900L,
            payment.getReservation(),
            payment,
            "tk_issued_1",
            "nonce-issued-1",
            TicketStatus.ISSUED);
    when(userNotificationRepository.existsByDedupeKey("TICKET_ISSUED:pay_1")).thenReturn(false);
    when(userNotificationRepository.save(any(UserNotification.class)))
        .thenThrow(new DataIntegrityViolationException("duplicate"));

    assertDoesNotThrow(() -> service.notifyTicketIssued(payment, ticket));

    verify(userNotificationRepository).save(any(UserNotification.class));
  }

  @Test
  void notifyPaymentSuccess_shouldScheduleEmailDeliveryAfterCommit() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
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
      service.notifyPaymentSuccess(payment);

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
  void notifyPaymentSuccess_shouldDeliverImmediatelyWhenSynchronizationIsNotActive() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
    when(userNotificationRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);
    when(userNotificationRepository.save(any(UserNotification.class)))
        .thenAnswer(
            invocation -> {
              UserNotification notification = invocation.getArgument(0);
              ReflectionTestUtils.setField(notification, "id", 701L);
              return notification;
            });

    service.notifyPaymentSuccess(payment);

    verify(notificationEmailDeliveryService).deliver(701L);
    verify(notificationSmsDeliveryService).deliver(701L);
  }

  @Test
  void notifyTicketGiftRequested_shouldFallbackToTicketNumberWhenRequestedAtMissing() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
    Ticket ticket =
        com.ticketwar.backend.support.DomainFixtures.ticket(
            901L,
            payment.getReservation(),
            payment,
            "tk_gift_without_requested_at",
            "nonce-gift-0",
            TicketStatus.ISSUED);
    when(userNotificationRepository.existsByDedupeKey(
            "TICKET_GIFT_REQUESTED:tk_gift_without_requested_at:20"))
        .thenReturn(false);

    service.notifyTicketGiftRequested(ticket, 10L, 20L);

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository).save(captor.capture());
    assertEquals(
        "TICKET_GIFT_REQUESTED:tk_gift_without_requested_at:20", captor.getValue().getDedupeKey());
  }

  @Test
  void notifyTicketGiftEvents_shouldSaveRequestScopedGiftNotifications() {
    Payment payment = paymentFixture(PaymentStatus.SUCCESS);
    Ticket ticket =
        com.ticketwar.backend.support.DomainFixtures.ticket(
            901L,
            payment.getReservation(),
            payment,
            "tk_gift_1",
            "nonce-gift-1",
            TicketStatus.ISSUED);
    OffsetDateTime requestedAt = OffsetDateTime.parse("2026-06-20T18:00:00+09:00");
    ticket.requestGift(10L, 20L, "즐겁게 보고 와!", requestedAt, requestedAt.plusHours(24));
    when(userNotificationRepository.existsByDedupeKey(any())).thenReturn(false);

    service.notifyTicketGiftRequested(ticket, 10L, 20L);
    service.notifyTicketGiftAccepted(ticket, 10L, 20L);
    service.notifyTicketGiftDeclined(ticket, 10L, 20L);
    service.notifyTicketGiftRevoked(ticket, 10L, 20L);
    service.notifyTicketGiftExpired(ticket, 10L, 20L);

    ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
    verify(userNotificationRepository, org.mockito.Mockito.times(6)).save(captor.capture());
    assertEquals(
        List.of(
            NotificationType.TICKET_GIFT_REQUESTED,
            NotificationType.TICKET_GIFT_ACCEPTED,
            NotificationType.TICKET_GIFT_DECLINED,
            NotificationType.TICKET_GIFT_REVOKED,
            NotificationType.TICKET_GIFT_EXPIRED,
            NotificationType.TICKET_GIFT_EXPIRED),
        captor.getAllValues().stream().map(UserNotification::getType).toList());
    assertEquals(
        List.of(20L, 10L, 10L, 20L, 10L, 20L),
        captor.getAllValues().stream().map(UserNotification::getUserId).toList());
    assertTrue(
        captor.getAllValues().stream()
            .allMatch(
                notification -> notification.getDedupeKey().contains(requestedAt.toString())));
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

  private Payment paymentFixture(PaymentStatus status) {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(200L, 10L, game, seat, ReservationStatus.CONFIRMED, OffsetDateTime.now());
    return payment(300L, reservation, "pay_1", "idem_1", 100000, status);
  }
}
