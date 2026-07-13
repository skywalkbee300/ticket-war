package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.service.TicketService;
import org.springframework.stereotype.Component;

@Component
public class PaymentTicketAdapter implements PaymentTicketPort {

  private final TicketService ticketService;

  public PaymentTicketAdapter(TicketService ticketService) {
    this.ticketService = ticketService;
  }

  @Override
  public Ticket issueForPaymentSuccess(Payment payment) {
    return ticketService.issueForPaymentSuccess(payment);
  }

  @Override
  public void cancelIssuedTicketByPayment(
      Payment payment, String reason, String actorType, Long actorId) {
    ticketService.cancelIssuedTicketByPayment(payment, reason, actorType, actorId);
  }
}
