package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.integration.reporting.SettlementPaymentProjectionPort;
import com.ticketwar.backend.payment.service.PaymentService;
import org.springframework.stereotype.Component;

@Component
public class SettlementPaymentProjectionAdapter implements SettlementPaymentProjectionPort {

  private final PaymentService paymentService;

  public SettlementPaymentProjectionAdapter(PaymentService paymentService) {
    this.paymentService = paymentService;
  }

  @Override
  public void syncGamePayments(Long gameId) {
    paymentService.syncGamePaymentSnapshots(gameId);
  }
}
