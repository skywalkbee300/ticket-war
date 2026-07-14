package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.payment.entity.Payment;

public interface PaymentTicketPort {

  PaymentTicketResult issueForPaymentSuccess(Payment payment);

  void cancelIssuedTicketByPayment(Payment payment, String reason, String actorType, Long actorId);
}
