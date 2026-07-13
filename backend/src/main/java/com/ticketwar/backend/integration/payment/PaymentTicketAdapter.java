package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.ticket.service.TicketService;
import org.springframework.stereotype.Component;

@Component
public class PaymentTicketAdapter implements PaymentTicketPort {

  private final TicketService ticketService;

  public PaymentTicketAdapter(TicketService ticketService) {
    this.ticketService = ticketService;
  }

  @Override
  public PaymentTicketResult issueForPaymentSuccess(Payment payment) {
    var ticket = ticketService.issueForPaymentSuccess(payment);
    return new PaymentTicketResult(
        ticket.getId(),
        ticket.getTicketNumber(),
        ticket.getReservation().getId(),
        ticket.getStatus().name());
  }

  @Override
  public void cancelIssuedTicketByPayment(
      Payment payment, String reason, String actorType, Long actorId) {
    ticketService.cancelIssuedTicketByPayment(payment, reason, actorType, actorId);
  }
}
