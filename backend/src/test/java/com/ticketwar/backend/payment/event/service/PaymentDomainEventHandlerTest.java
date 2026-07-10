package com.ticketwar.backend.payment.event.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.integration.payment.PaymentNotificationPort;
import com.ticketwar.backend.integration.payment.PaymentResalePort;
import com.ticketwar.backend.integration.payment.PaymentSeatEventPort;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.integration.payment.ReservationPaymentPort;
import com.ticketwar.backend.msa.event.consumer.DomainEventConsumerInboxService;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventType;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentDomainEventHandlerTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-06T03:00:00Z"), ZoneId.of("Asia/Seoul"));

  @Mock private PaymentRepository paymentRepository;
  @Mock private ReservationPaymentPort reservationPort;
  @Mock private PaymentTicketPort ticketPort;
  @Mock private PaymentNotificationPort notificationPort;
  @Mock private PaymentResalePort resalePort;
  @Mock private PaymentSeatEventPort seatEventPort;
  @Mock private DomainEventConsumerInboxService consumerInboxService;

  private PaymentDomainEventHandler eventHandler;

  @BeforeEach
  void setUp() {
    doAnswer(
            invocation -> {
              Runnable action = invocation.getArgument(2);
              action.run();
              return null;
            })
        .when(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), anyString(), any(Runnable.class));
    eventHandler =
        new PaymentDomainEventHandler(
            paymentRepository,
            reservationPort,
            ticketPort,
            notificationPort,
            resalePort,
            seatEventPort,
            consumerInboxService,
            FIXED_CLOCK);
  }

  @Test
  void handle_shouldIssueTicketAndNotify_whenPaymentSucceededEventArrives() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation = reservation(201L, 10L, game, seat, ReservationStatus.CONFIRMED, null);
    Payment payment =
        payment(301L, reservation, "pay-success", "idem-success", 120000, PaymentStatus.SUCCESS);
    when(paymentRepository.findByPaymentRequestId("pay-success")).thenReturn(Optional.of(payment));

    eventHandler.handle(payload(PaymentDomainEventType.PAYMENT_SUCCEEDED, payment, null));

    verify(reservationPort).confirmForPaymentSuccess(payment);
    verify(ticketPort).issueForPaymentSuccess(payment);
    verify(notificationPort).notifyPaymentSuccess(payment);
    InOrder consumerOrder = inOrder(consumerInboxService);
    consumerOrder
        .verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("reservation"), any(Runnable.class));
    consumerOrder
        .verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("ticket"), any(Runnable.class));
    verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("reservation"), any(Runnable.class));
    verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("ticket"), any(Runnable.class));
    verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("notification"), any(Runnable.class));
    verify(resalePort, never()).issueOfferForReleasedSeat(any(Seat.class));
  }

  @Test
  void handle_shouldStopDependentConsumersAndExposeFailure_whenTicketSagaStepFails() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation = reservation(201L, 10L, game, seat, ReservationStatus.CONFIRMED, null);
    Payment payment =
        payment(301L, reservation, "pay-success", "idem-success", 120000, PaymentStatus.SUCCESS);
    when(paymentRepository.findByPaymentRequestId("pay-success")).thenReturn(Optional.of(payment));
    doThrow(new IllegalStateException("ticket-service down"))
        .when(ticketPort)
        .issueForPaymentSuccess(payment);

    PaymentDomainEventSagaException exception =
        assertThrows(
            PaymentDomainEventSagaException.class,
            () ->
                eventHandler.handle(
                    payload(PaymentDomainEventType.PAYMENT_SUCCEEDED, payment, null)));

    assertEquals("payment.succeeded.v1", exception.getEventType());
    assertEquals(List.of("ticket"), exception.getFailedConsumers());
    assertEquals("ticket-service down", exception.getCause().getMessage());
    verify(reservationPort).confirmForPaymentSuccess(payment);
    verify(ticketPort).issueForPaymentSuccess(payment);
    verify(notificationPort, never()).notifyPaymentSuccess(any(Payment.class));
  }

  @Test
  void handle_shouldCancelTicketNotifyRefundAndPublishHeldEvent_whenRefundCompletedEventArrives() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    Reservation reservation = reservation(201L, 10L, game, seat, ReservationStatus.CANCELLED, null);
    Payment payment =
        payment(301L, reservation, "pay-refund", "idem-refund", 120000, PaymentStatus.CANCELLED);
    when(paymentRepository.findByPaymentRequestId("pay-refund")).thenReturn(Optional.of(payment));
    when(resalePort.issueOfferForReleasedSeat(seat))
        .thenAnswer(
            invocation -> {
              seat.markAdminHeld();
              return true;
            });

    eventHandler.handle(payload(PaymentDomainEventType.PAYMENT_REFUND_COMPLETED, payment, "환불"));

    verify(reservationPort).cancelForPaymentCancellation(payment);
    verify(ticketPort).cancelIssuedTicketByPayment(payment, "환불", "ADMIN", 99L);
    verify(notificationPort).notifyRefundCompleted(payment, "환불");
    verify(resalePort).issueOfferForReleasedSeat(seat);
    verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("reservation"), any(Runnable.class));
    verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("ticket"), any(Runnable.class));
    verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("notification"), any(Runnable.class));
    verify(consumerInboxService)
        .process(any(PaymentDomainEventPayload.class), eq("resale"), any(Runnable.class));
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPort).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_HELD, eventCaptor.getValue().eventType());
    assertEquals("ADMIN_HELD", eventCaptor.getValue().seatStatus());
  }

  @Test
  void handle_shouldNotifyCancellation_whenFailedEventRepresentsReadyPaymentCancellation() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    Reservation reservation = reservation(201L, 10L, game, seat, ReservationStatus.CANCELLED, null);
    Payment payment =
        payment(
            301L, reservation, "pay-cancelled", "idem-cancelled", 120000, PaymentStatus.CANCELLED);
    when(paymentRepository.findByPaymentRequestId("pay-cancelled"))
        .thenReturn(Optional.of(payment));

    eventHandler.handle(payload(PaymentDomainEventType.PAYMENT_FAILED, payment, "사용자 취소"));

    verify(reservationPort).cancelForPaymentCancellation(payment);
    verify(notificationPort).notifyPaymentCancelled(payment, "사용자 취소");
    verify(ticketPort, never()).issueForPaymentSuccess(any(Payment.class));
  }

  @Test
  void handle_shouldNotifyPaymentFailure_whenFailedEventRepresentsPaymentFailure() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    Reservation reservation = reservation(201L, 10L, game, seat, ReservationStatus.FAILED, null);
    Payment payment =
        payment(301L, reservation, "pay-failed", "idem-failed", 120000, PaymentStatus.FAILED);
    when(paymentRepository.findByPaymentRequestId("pay-failed")).thenReturn(Optional.of(payment));

    eventHandler.handle(payload(PaymentDomainEventType.PAYMENT_FAILED, payment, "PG timeout"));

    verify(reservationPort).failForPaymentFailure(payment);
    verify(notificationPort).notifyPaymentFailed(payment, "PG timeout");
    verify(notificationPort, never()).notifyPaymentCancelled(any(Payment.class), any());
  }

  private PaymentDomainEventPayload payload(
      PaymentDomainEventType type, Payment payment, String reason) {
    Reservation reservation = payment.getReservation();
    return new PaymentDomainEventPayload(
        "event-1",
        type.eventType(),
        type.version(),
        OffsetDateTime.now(FIXED_CLOCK),
        payment.getId(),
        payment.getPaymentRequestId(),
        reservation.getId(),
        reservation.getGame().getId(),
        reservation.getSeat().getId(),
        reservation.getUserId(),
        payment.getAmount(),
        payment.getStatus().name(),
        payment.getBookingChannel().name(),
        reason,
        "ADMIN",
        99L,
        "payment:" + payment.getPaymentRequestId() + ":test:v1",
        "trace-1");
  }
}
