package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.ticket.entity.Ticket;

public interface PaymentTicketPort {

  Ticket issueForPaymentSuccess(Payment payment);

  void cancelIssuedTicketByPayment(Payment payment, String reason, String actorType, Long actorId);
}
