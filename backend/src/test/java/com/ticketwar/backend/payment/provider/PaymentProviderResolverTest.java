package com.ticketwar.backend.payment.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentProviderResolverTest {

  @Test
  void resolve_shouldReturnAdapter_whenProviderIsSupported() {
    PaymentProviderAdapter adapter = mock(PaymentProviderAdapter.class);
    when(adapter.providerCode()).thenReturn("TICKET_WAR_SANDBOX");
    PaymentProviderResolver resolver = new PaymentProviderResolver(List.of(adapter));

    PaymentProviderAdapter resolved = resolver.resolve("ticket_war_sandbox");

    assertEquals(adapter, resolved);
  }

  @Test
  void resolve_shouldThrow_whenProviderIsUnsupported() {
    PaymentProviderAdapter adapter = mock(PaymentProviderAdapter.class);
    when(adapter.providerCode()).thenReturn("TICKET_WAR_SANDBOX");
    PaymentProviderResolver resolver = new PaymentProviderResolver(List.of(adapter));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> resolver.resolve("UNKNOWN_PROVIDER"));

    assertEquals(PaymentErrorCode.PAYMENT_PROVIDER_NOT_SUPPORTED, exception.getErrorCode());
  }
}
