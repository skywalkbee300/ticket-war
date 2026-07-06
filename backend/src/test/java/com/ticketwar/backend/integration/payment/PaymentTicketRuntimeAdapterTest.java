package com.ticketwar.backend.integration.payment;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketServiceClient;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentTicketRuntimeAdapterTest {

  @Mock private PaymentTicketAdapter localAdapter;
  @Mock private ExternalTicketServiceClient externalTicketServiceClient;
  @Mock private TicketRepository ticketRepository;
  @Mock private Ticket existingTicket;

  private MsaRuntimeProperties properties;
  private PaymentTicketRuntimeAdapter adapter;

  @BeforeEach
  void setUp() {
    properties = new MsaRuntimeProperties();
    adapter =
        new PaymentTicketRuntimeAdapter(
            properties, localAdapter, externalTicketServiceClient, ticketRepository);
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
  void issueForPaymentSuccess_shouldSkipTicketServiceWhenTicketAlreadyExists() {
    properties.setTicketEnabled(true);
    Payment payment = paymentFixture();
    when(ticketRepository.findByPaymentId(1L)).thenReturn(Optional.of(existingTicket));

    adapter.issueForPaymentSuccess(payment);

    verify(externalTicketServiceClient, never()).issue(any());
    verify(localAdapter, never()).issueForPaymentSuccess(payment);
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
