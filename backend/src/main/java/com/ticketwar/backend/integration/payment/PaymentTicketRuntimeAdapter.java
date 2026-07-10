package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketIssueRequest;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketOperationRequest;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketOperationResponse;
import com.ticketwar.backend.integration.ticketservice.ExternalTicketServiceClient;
import com.ticketwar.backend.payment.entity.Payment;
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

  public PaymentTicketRuntimeAdapter(
      MsaRuntimeProperties msaRuntimeProperties,
      PaymentTicketAdapter localAdapter,
      ExternalTicketServiceClient externalTicketServiceClient) {
    this.msaRuntimeProperties = msaRuntimeProperties;
    this.localAdapter = localAdapter;
    this.externalTicketServiceClient = externalTicketServiceClient;
  }

  @Override
  public void issueForPaymentSuccess(Payment payment) {
    if (!msaRuntimeProperties.isTicketEnabled()) {
      localAdapter.issueForPaymentSuccess(payment);
      return;
    }
    try {
      ExternalTicketOperationResponse response =
          externalTicketServiceClient.issue(
              new ExternalTicketIssueRequest(
                  eventId("ticket-issue"),
                  payment.getPaymentRequestId(),
                  payment.getReservation().getId(),
                  payment.getId(),
                  payment.getUserId(),
                  payment.getGameId(),
                  payment.getSeatId(),
                  payment.getReservation().getStatus().name(),
                  payment.getStatus().name(),
                  payment.getReservation().getDeliveryMethod().name(),
                  payment.getBookingChannel().name(),
                  payment.getBookingAudienceType().name(),
                  "Payment succeeded"));
      requireAccepted(response, "ticket-service issue");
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
    if (payment.getPaymentRequestId() == null || payment.getPaymentRequestId().isBlank()) {
      return;
    }
    try {
      ExternalTicketOperationResponse response =
          externalTicketServiceClient.cancelByPaymentRequestId(
              payment.getPaymentRequestId(),
              new ExternalTicketOperationRequest(eventId("ticket-cancel"), reason, actorId, null));
      requireAccepted(response, "ticket-service cancel", "TICKET_NOT_ISSUED");
    } catch (RestClientException exception) {
      throw upstreamUnavailable("ticket-service cancel failed", exception);
    }
  }

  private void requireAccepted(
      ExternalTicketOperationResponse response, String operation, String... allowedIgnoredReasons) {
    if (response == null) {
      throw new BusinessException(
          CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE, operation + " returned empty response");
    }
    if (response.applied()
        || response.duplicate()
        || isAllowedIgnored(response, allowedIgnoredReasons)) {
      return;
    }
    throw new BusinessException(
        CommonErrorCode.INVALID_REQUEST,
        operation + " rejected: " + safeIgnoredReason(response.ignoredReason()));
  }

  private boolean isAllowedIgnored(
      ExternalTicketOperationResponse response, String... allowedIgnoredReasons) {
    if (response.ignoredReason() == null || allowedIgnoredReasons == null) {
      return false;
    }
    for (String allowedIgnoredReason : allowedIgnoredReasons) {
      if (response.ignoredReason().equals(allowedIgnoredReason)) {
        return true;
      }
    }
    return false;
  }

  private String safeIgnoredReason(String ignoredReason) {
    return ignoredReason == null || ignoredReason.isBlank() ? "UNKNOWN" : ignoredReason;
  }

  private String eventId(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
  }

  private BusinessException upstreamUnavailable(String detail, RestClientException exception) {
    return new BusinessException(
        CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE, detail + ": " + exception.getMessage());
  }
}
