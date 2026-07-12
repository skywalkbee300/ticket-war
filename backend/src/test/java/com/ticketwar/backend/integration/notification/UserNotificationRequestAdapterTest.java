package com.ticketwar.backend.integration.notification;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static com.ticketwar.backend.support.DomainFixtures.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.backend.notification.outbox.service.NotificationRequestOutboxService;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserNotificationRequestAdapterTest {

  @Mock private NotificationRequestOutboxService outboxService;
  @Mock private UserRepository userRepository;

  private UserNotificationRequestAdapter adapter;

  @BeforeEach
  void setUp() {
    adapter =
        new UserNotificationRequestAdapter(
            outboxService,
            userRepository,
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void notifyPaymentSuccess_shouldEnqueueNotificationRequestPayload() {
    Payment payment = paymentFixture();
    var recipient = user(10L, "fan@example.com", "encoded", Role.USER);
    recipient.updateProfile("야구팬", "010-1234-5678");
    org.mockito.Mockito.when(userRepository.findById(10L))
        .thenReturn(java.util.Optional.of(recipient));

    adapter.notifyPaymentSuccess(payment);

    ArgumentCaptor<NotificationRequestPayload> captor =
        ArgumentCaptor.forClass(NotificationRequestPayload.class);
    verify(outboxService).enqueue(eq("PAYMENT"), eq("pay_1"), captor.capture());
    NotificationRequestPayload payload = captor.getValue();
    assertEquals(10L, payload.userId());
    assertEquals(NotificationType.PAYMENT_SUCCESS, payload.type());
    assertEquals("PAYMENT", payload.targetType());
    assertEquals("pay_1", payload.targetId());
    assertEquals("PAYMENT_SUCCESS:pay_1", payload.dedupeKey());
    assertEquals("fan@example.com", payload.recipientEmail());
    assertEquals("010-1234-5678", payload.recipientPhoneNumber());
    assertEquals(OffsetDateTime.parse("2026-07-12T00:00:00Z"), payload.recipientContactUpdatedAt());
  }

  @Test
  void notifyPaymentFailed_shouldEnqueueNotificationRequestPayload() {
    Payment payment = paymentFixture();

    adapter.notifyPaymentFailed(payment, "PG timeout");

    ArgumentCaptor<NotificationRequestPayload> captor =
        ArgumentCaptor.forClass(NotificationRequestPayload.class);
    verify(outboxService).enqueue(eq("PAYMENT"), eq("pay_1"), captor.capture());
    NotificationRequestPayload payload = captor.getValue();
    assertEquals(10L, payload.userId());
    assertEquals(NotificationType.PAYMENT_FAILED, payload.type());
    assertEquals("PAYMENT", payload.targetType());
    assertEquals("pay_1", payload.targetId());
    assertEquals("PAYMENT_FAILED:pay_1", payload.dedupeKey());
  }

  @Test
  void notifyGameCanceled_shouldEnqueueOnlyUniqueUsers() {
    Game game = game(1L);
    game.cancel("우천 취소");

    adapter.notifyGameCanceled(game, Arrays.asList(10L, null, 10L, 11L), "우천 취소");

    ArgumentCaptor<NotificationRequestPayload> captor =
        ArgumentCaptor.forClass(NotificationRequestPayload.class);
    verify(outboxService, times(2)).enqueue(eq("GAME"), eq("1"), captor.capture());
    assertEquals(
        List.of(10L, 11L),
        captor.getAllValues().stream().map(NotificationRequestPayload::userId).toList());
    assertEquals(
        List.of("GAME_CANCELED:1:10", "GAME_CANCELED:1:11"),
        captor.getAllValues().stream().map(NotificationRequestPayload::dedupeKey).toList());
  }

  private Payment paymentFixture() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(200L, 10L, game, seat, ReservationStatus.CONFIRMED, OffsetDateTime.now());
    return payment(300L, reservation, "pay_1", "idem_1", 100000, PaymentStatus.SUCCESS);
  }
}
