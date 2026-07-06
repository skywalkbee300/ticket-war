package com.ticketwar.backend.payment.event.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventOutbox;
import com.ticketwar.backend.payment.event.repository.PaymentDomainEventOutboxRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentDomainEventOutboxServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-06T03:00:00Z"), ZoneId.of("Asia/Seoul"));

  @Mock private PaymentDomainEventOutboxRepository outboxRepository;
  @Mock private PaymentDomainEventOutboxItemProcessor itemProcessor;

  private PaymentDomainEventOutboxService outboxService;

  @BeforeEach
  void setUp() {
    outboxService =
        new PaymentDomainEventOutboxService(outboxRepository, itemProcessor, FIXED_CLOCK);
  }

  @Test
  void publishPaymentSucceeded_shouldStoreOutboxAndProcessImmediatelyWithoutTransaction() {
    Payment payment = successPayment();
    when(outboxRepository.existsByDedupeKey("payment:pay-success:succeeded:v1")).thenReturn(false);
    when(outboxRepository.save(any(PaymentDomainEventOutbox.class)))
        .thenAnswer(
            invocation -> {
              PaymentDomainEventOutbox outbox = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(outbox, "id", 99L);
              return outbox;
            });

    outboxService.publishPaymentSucceeded(payment, "trace-1");

    ArgumentCaptor<PaymentDomainEventOutbox> outboxCaptor =
        ArgumentCaptor.forClass(PaymentDomainEventOutbox.class);
    verify(outboxRepository).save(outboxCaptor.capture());
    assertEquals("payment.succeeded.v1", outboxCaptor.getValue().getEventType());
    assertEquals("payment:pay-success:succeeded:v1", outboxCaptor.getValue().getDedupeKey());
    verify(itemProcessor).processOne(99L);
  }

  @Test
  void publishPaymentSucceeded_shouldSkipWhenDedupeKeyAlreadyExists() {
    Payment payment = successPayment();
    when(outboxRepository.existsByDedupeKey("payment:pay-success:succeeded:v1")).thenReturn(true);

    outboxService.publishPaymentSucceeded(payment, "trace-1");

    verify(outboxRepository, never()).save(any(PaymentDomainEventOutbox.class));
    verify(itemProcessor, never()).processOne(any());
  }

  private Payment successPayment() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation = reservation(201L, 10L, game, seat, ReservationStatus.CONFIRMED, null);
    return payment(301L, reservation, "pay-success", "idem-success", 120000, PaymentStatus.SUCCESS);
  }
}
