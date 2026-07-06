package com.ticketwar.backend.payment.event.service;

import com.ticketwar.backend.payment.entity.Payment;

public interface PaymentDomainEventPublisher {

  void publishPaymentSucceeded(Payment payment, String traceId);

  void publishPaymentFailed(Payment payment, String reason, String traceId);

  void publishPaymentRefundCompleted(
      Payment payment, String reason, String actorType, Long actorId, String traceId);
}
