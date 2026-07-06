package com.ticketwar.backend.integration.payment;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketServiceClient;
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
class PaymentTicketRuntimeAdapterTest {

  @Mock private PaymentTicketAdapter localAdapter;
  @Mock private ExternalTicketServiceClient externalTicketServiceClient;

  private MsaRuntimeProperties properties;
  private PaymentTicketRuntimeAdapter adapter;

  @BeforeEach
  void setUp() {
    properties = new MsaRuntimeProperties();
    adapter =
        new PaymentTicketRuntimeAdapter(properties, localAdapter, externalTicketServiceClient);
  }

  @Test
  void issueForPaymentSuccess_shouldUseLocalAdapterWhenTicketMsaDisabled() {
    Payment payment = paymentFixture();

    adapter.issueForPaymentSuccess(payment);

    verify(localAdapter).issueForPaymentSuccess(payment);
    verify(externalTicketServiceClient, never()).issue(any());
  }

  @Test
  void issueForPaymentSuccess_shouldUseTicketServiceWhenTicketMsaEnabled() {
    properties.setTicketEnabled(true);
    Payment payment = paymentFixture();

    adapter.issueForPaymentSuccess(payment);

    verify(externalTicketServiceClient)
        .issue(
            argThat(
                request ->
                    "pay_1".equals(request.paymentRequestId())
                        && Long.valueOf(1001L).equals(request.reservationId())));
    verify(localAdapter, never()).issueForPaymentSuccess(payment);
  }

  @Test
  void cancelIssuedTicketByPayment_shouldUseLocalAdapterWhenTicketMsaDisabled() {
    Payment payment = paymentFixture();

    adapter.cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L);

    verify(localAdapter).cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L);
    verify(externalTicketServiceClient, never()).cancelByPaymentRequestId(any(), any());
  }

  @Test
  void cancelIssuedTicketByPayment_shouldUseTicketServiceByPaymentRequestIdWhenTicketMsaEnabled() {
    properties.setTicketEnabled(true);
    Payment payment = paymentFixture();

    adapter.cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L);

    verify(externalTicketServiceClient)
        .cancelByPaymentRequestId(
            argThat(paymentRequestId -> "pay_1".equals(paymentRequestId)),
            argThat(
                request ->
                    "refund".equals(request.reason())
                        && Long.valueOf(99L).equals(request.actorId())));
    verify(localAdapter, never()).cancelIssuedTicketByPayment(any(), any(), any(), any());
  }

  private Payment paymentFixture() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            1001L,
            10L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    return payment(1L, reservation, "pay_1", "idem_1", 100000, PaymentStatus.SUCCESS);
  }
}
