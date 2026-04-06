package com.ticketwar.backend.payment.provider;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class PaymentProviderResolver {

  private final Map<String, PaymentProviderAdapter> adapterByCode;

  public PaymentProviderResolver(List<PaymentProviderAdapter> adapters) {
    this.adapterByCode =
        adapters.stream()
            .collect(
                Collectors.toMap(
                    adapter -> normalize(adapter.providerCode()),
                    Function.identity(),
                    (left, right) -> left));
  }

  public PaymentProviderAdapter resolve(String providerCode) {
    String normalized = normalize(providerCode);
    PaymentProviderAdapter adapter = adapterByCode.get(normalized);
    if (adapter == null) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_PROVIDER_NOT_SUPPORTED);
    }
    return adapter;
  }

  private static String normalize(String providerCode) {
    return providerCode == null ? "" : providerCode.trim().toUpperCase(Locale.ROOT);
  }
}
