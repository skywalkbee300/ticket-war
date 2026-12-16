package com.ticketwar.paymentservice.saga;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ticketwar.paymentservice.payment.dto.*;
import com.ticketwar.paymentservice.payment.repository.*;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import com.ticketwar.paymentservice.payment.toss.TossCheckoutService;
import java.util.*;
import org.junit.jupiter.api.Test;

class PaymentCompensationServiceTest {
  private final PaymentCommandStore store = mock(PaymentCommandStore.class);
  private final PaymentOperationService operations = mock(PaymentOperationService.class);
  private final TossCheckoutService toss = mock(TossCheckoutService.class);
  private final PaymentCompensationService service =
      new PaymentCompensationService(store, operations, toss);
  private final PaymentRecord payment = mock(PaymentRecord.class);
  private final PaymentOperationRequestDto request =
      new PaymentOperationRequestDto("event", "refund", null);

  @Test
  void providerFailureNeverFallsBackToDatabaseCancellation() {
    when(store.findByPaymentRequestId("pay")).thenReturn(Optional.of(payment));
    when(toss.ownsPayment("pay")).thenReturn(true);
    when(toss.compensate("pay", "refund", "trace")).thenThrow(new IllegalStateException("PG down"));
    assertThatThrownBy(() -> service.cancel("pay", request, "trace")).hasMessage("PG down");
    verifyNoInteractions(operations);
  }

  @Test
  void missingProviderOrderFailsClosed() {
    when(store.findByPaymentRequestId("pay")).thenReturn(Optional.of(payment));
    when(payment.providerCode()).thenReturn("TOSS_PAYMENTS");
    assertThatThrownBy(() -> service.cancel("pay", request, "trace"))
        .hasMessageContaining("verified refund adapter");
    verifyNoInteractions(operations);
  }

  @Test
  void confirmedWholeOrderRefundAllowsCompletion() {
    when(store.findByPaymentRequestId("pay")).thenReturn(Optional.of(payment));
    when(toss.ownsPayment("pay")).thenReturn(true);
    when(toss.compensate("pay", "refund", "trace"))
        .thenReturn(
            new PublicPaymentBatchResultResponseDto(
                List.of(new PublicPaymentResultResponseDto("pay", "CANCELLED", null, null, null))));
    assertThat(service.cancel("pay", request, "trace").status()).isEqualTo("CANCELLED");
    verifyNoInteractions(operations);
  }
}
