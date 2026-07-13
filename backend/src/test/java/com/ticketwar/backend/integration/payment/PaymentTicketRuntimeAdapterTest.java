package com.ticketwar.backend.integration.payment;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketOperationResponse;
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
    when(externalTicketServiceClient.issue(any())).thenReturn(issuedTicketResponse());

    PaymentTicketResult result = adapter.issueForPaymentSuccess(payment);

    verify(externalTicketServiceClient)
        .issue(
            argThat(
                request ->
                    "pay_1".equals(request.paymentRequestId())
                        && Long.valueOf(1001L).equals(request.reservationId())
                        && request.stadiumName() != null
                        && request.section() != null
                        && request.paymentAmount() == 100000));
    verify(localAdapter, never()).issueForPaymentSuccess(payment);
    assertThat(result.ticketNumber()).isEqualTo("TW-1");
    assertThat(result.status()).isEqualTo("ISSUED");
  }

  @Test
  void issueForPaymentSuccess_shouldRejectIncompleteTicketServiceResponse() {
    properties.setTicketEnabled(true);
    Payment payment = paymentFixture();
    when(externalTicketServiceClient.issue(any()))
        .thenReturn(
            new ExternalTicketOperationResponse(
                1L, null, 1001L, 1L, "ISSUED", true, false, null, now()));

    assertThatThrownBy(() -> adapter.issueForPaymentSuccess(payment))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("incomplete ticket data");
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
    when(externalTicketServiceClient.cancelByPaymentRequestId(any(), any()))
        .thenReturn(cancelledTicketResponse());

    adapter.cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L);

    verify(externalTicketServiceClient)
        .cancelByPaymentRequestId(
            argThat(paymentRequestId -> "pay_1".equals(paymentRequestId)),
            argThat(
                request ->
                    "refund".equals(request.reason())
                        && Long.valueOf(99L).equals(request.actorId())));
    verify(localAdapter, never()).cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L);
  }

  @Test
  void cancelIssuedTicketByPayment_shouldAllowNotIssuedNoopWhenTicketMsaEnabled() {
    properties.setTicketEnabled(true);
    Payment payment = paymentFixture();
    when(externalTicketServiceClient.cancelByPaymentRequestId(any(), any()))
        .thenReturn(
            new ExternalTicketOperationResponse(
                null, null, null, null, "NOT_ISSUED", false, false, "TICKET_NOT_ISSUED", now()));

    adapter.cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L);

    verify(localAdapter, never()).cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L);
  }

  @Test
  void cancelIssuedTicketByPayment_shouldThrowWhenTicketServiceRejectsCancel() {
    properties.setTicketEnabled(true);
    Payment payment = paymentFixture();
    when(externalTicketServiceClient.cancelByPaymentRequestId(any(), any()))
        .thenReturn(
            new ExternalTicketOperationResponse(
                1L, "TW-1", 1001L, 1L, "CHECKED_IN", false, false, "ALREADY_CHECKED_IN", now()));

    assertThatThrownBy(() -> adapter.cancelIssuedTicketByPayment(payment, "refund", "ADMIN", 99L))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("ALREADY_CHECKED_IN");
  }

  private ExternalTicketOperationResponse issuedTicketResponse() {
    return new ExternalTicketOperationResponse(
        1L, "TW-1", 1001L, 1L, "ISSUED", true, false, null, now());
  }

  private ExternalTicketOperationResponse cancelledTicketResponse() {
    return new ExternalTicketOperationResponse(
        1L, "TW-1", 1001L, 1L, "CANCELLED", true, false, null, now());
  }

  private OffsetDateTime now() {
    return OffsetDateTime.parse("2026-07-06T10:00:00Z");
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
