package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketIssueRequest;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketOperationRequest;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketServiceClient;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Primary
@Component
public class PaymentTicketRuntimeAdapter implements PaymentTicketPort {

  private final MsaRuntimeProperties msaRuntimeProperties;
  private final PaymentTicketAdapter localAdapter;
  private final ExternalTicketServiceClient externalTicketServiceClient;
  private final TicketRepository ticketRepository;

  public PaymentTicketRuntimeAdapter(
      MsaRuntimeProperties msaRuntimeProperties,
      PaymentTicketAdapter localAdapter,
      ExternalTicketServiceClient externalTicketServiceClient,
      TicketRepository ticketRepository) {
    this.msaRuntimeProperties = msaRuntimeProperties;
    this.localAdapter = localAdapter;
    this.externalTicketServiceClient = externalTicketServiceClient;
    this.ticketRepository = ticketRepository;
  }

  @Override
  public void issueForPaymentSuccess(Payment payment) {
    if (!msaRuntimeProperties.isTicketEnabled()) {
      localAdapter.issueForPaymentSuccess(payment);
      return;
    }
    if (payment.getId() != null && ticketRepository.findByPaymentId(payment.getId()).isPresent()) {
      return;
    }
    try {
      externalTicketServiceClient.issue(
          new ExternalTicketIssueRequest(
              eventId("ticket-issue"),
              payment.getPaymentRequestId(),
              payment.getReservation().getId(),
              "Payment succeeded"));
    } catch (RestClientException exception) {
      throw upstreamUnavailable("ticket-service issue failed", exception);
    }
  }

  @Override
  public void cancelIssuedTicketByPayment(
      Payment payment, String reason, String actorType, Long actorId) {
    if (!msaRuntimeProperties.isTicketEnabled()) {
      localAdapter.cancelIssuedTicketByPayment(payment, reason, actorType, actorId);
      return;
    }
    if (payment.getId() == null) {
      return;
    }
    Ticket ticket = ticketRepository.findByPaymentId(payment.getId()).orElse(null);
    if (ticket == null) {
      return;
    }
    try {
      externalTicketServiceClient.cancel(
          ticket.getTicketNumber(),
          new ExternalTicketOperationRequest(eventId("ticket-cancel"), reason, actorId, null));
    } catch (RestClientException exception) {
      throw upstreamUnavailable("ticket-service cancel failed", exception);
    }
  }

  private String eventId(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
  }

  private BusinessException upstreamUnavailable(String detail, RestClientException exception) {
    return new BusinessException(
        CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE, detail + ": " + exception.getMessage());
  }
}
