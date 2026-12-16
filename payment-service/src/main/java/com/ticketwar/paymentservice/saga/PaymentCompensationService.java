package com.ticketwar.paymentservice.saga;

import com.ticketwar.paymentservice.payment.dto.PaymentOperationRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationResponseDto;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import com.ticketwar.paymentservice.payment.toss.TossCheckoutService;
import org.springframework.stereotype.Service;

@Service
public class PaymentCompensationService {
  private final PaymentCommandStore payments;
  private final PaymentOperationService operations;
  private final TossCheckoutService toss;

  public PaymentCompensationService(
      PaymentCommandStore payments, PaymentOperationService operations, TossCheckoutService toss) {
    this.payments = payments;
    this.operations = operations;
    this.toss = toss;
  }

  public PaymentOperationResponseDto cancel(
      String paymentId, PaymentOperationRequestDto request, String traceId) {
    var payment =
        payments
            .findByPaymentRequestId(paymentId)
            .orElseThrow(() -> new IllegalStateException("Payment not found."));
    if (toss.ownsPayment(paymentId)) {
      var result = toss.compensate(paymentId, request == null ? null : request.reason(), traceId);
      if (result.payments().stream().anyMatch(item -> !"CANCELLED".equals(item.paymentStatus()))) {
        throw new IllegalStateException("Provider refund is not complete.");
      }
      var target =
          result.payments().stream()
              .filter(item -> paymentId.equals(item.paymentRequestId()))
              .findFirst()
              .orElseThrow();
      return new PaymentOperationResponseDto(
          paymentId,
          payment.reservationId(),
          target.paymentStatus(),
          true,
          false,
          null,
          target.respondedAt());
    }
    if (payment.providerCode() != null && !"TICKET_WAR_SANDBOX".equals(payment.providerCode())) {
      throw new IllegalStateException("Payment provider requires a verified refund adapter.");
    }
    var result = operations.cancel(paymentId, request, traceId);
    if (!"CANCELLED".equals(result.status()))
      throw new IllegalStateException("Payment compensation is not complete.");
    return result;
  }
}
