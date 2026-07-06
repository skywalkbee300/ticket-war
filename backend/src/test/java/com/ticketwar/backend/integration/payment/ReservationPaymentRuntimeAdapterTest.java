package com.ticketwar.backend.integration.payment;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationServiceClient;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationSnapshotResponse;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReservationPaymentRuntimeAdapterTest {

  @Mock private ReservationPaymentAdapter localAdapter;
  @Mock private ExternalReservationServiceClient externalReservationServiceClient;

  private MsaRuntimeProperties properties;
  private ReservationPaymentRuntimeAdapter adapter;

  @BeforeEach
  void setUp() {
    properties = new MsaRuntimeProperties();
    adapter =
        new ReservationPaymentRuntimeAdapter(
            properties, localAdapter, externalReservationServiceClient);
  }

  @Test
  void confirmForPaymentSuccess_shouldUseLocalAdapterWhenReservationMsaDisabled() {
    Payment payment = paymentFixture();
    PaymentReservationTransitionResult expected =
        new PaymentReservationTransitionResult(
            1L, 1001L, 101L, "BOOKED", "CONFIRMED", 10L, OffsetDateTime.now().plusMinutes(5));
    when(localAdapter.confirmForPaymentSuccess(payment)).thenReturn(expected);

    PaymentReservationTransitionResult result = adapter.confirmForPaymentSuccess(payment);

    assertEquals(expected, result);
    verify(externalReservationServiceClient, never()).handlePaymentEvent(any());
  }

  @Test
  void confirmForPaymentSuccess_shouldUseReservationServiceWhenReservationMsaEnabled() {
    properties.setReservationEnabled(true);
    Payment payment = paymentFixture();
    when(externalReservationServiceClient.getReservation(1001L)).thenReturn(snapshot());

    PaymentReservationTransitionResult result = adapter.confirmForPaymentSuccess(payment);

    assertEquals(1L, result.gameId());
    assertEquals(1001L, result.reservationId());
    assertEquals(101L, result.seatId());
    assertEquals("BOOKED", result.seatStatus());
    assertEquals("CONFIRMED", result.reservationStatus());
    verify(externalReservationServiceClient)
        .handlePaymentEvent(
            argThat(
                request ->
                    "payment.succeeded.v1".equals(request.eventType())
                        && "pay_1".equals(request.paymentRequestId())
                        && Long.valueOf(1001L).equals(request.reservationId())));
    verify(localAdapter, never()).confirmForPaymentSuccess(payment);
  }

  private Payment paymentFixture() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            1001L,
            10L,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    return payment(1L, reservation, "pay_1", "idem_1", 100000, PaymentStatus.SUCCESS);
  }

  private ExternalReservationSnapshotResponse snapshot() {
    return new ExternalReservationSnapshotResponse(
        1001L,
        10L,
        1L,
        101L,
        "CONFIRMED",
        "BOOKED",
        OffsetDateTime.now().plusMinutes(5),
        OffsetDateTime.now(),
        null,
        null,
        "ONLINE",
        "GENERAL",
        100000,
        "ADULT",
        "MOBILE_QR");
  }
}
