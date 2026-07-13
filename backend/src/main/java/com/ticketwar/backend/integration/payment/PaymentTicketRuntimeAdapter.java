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
  public PaymentTicketResult issueForPaymentSuccess(Payment payment) {
    if (!msaRuntimeProperties.isTicketEnabled()) {
      return localAdapter.issueForPaymentSuccess(payment);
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
                  payment.getReservation().getGame().getStadiumName(),
                  payment.getReservation().getGame().getHomeTeam(),
                  payment.getReservation().getGame().getAwayTeam(),
                  payment.getReservation().getGame().getStartsAt(),
                  payment.getReservation().getGame().getStatus().name(),
                  payment.getReservation().getGame().getStatusReason(),
                  payment.getReservation().getSeat().getSection(),
                  payment.getReservation().getSeat().getRowLabel(),
                  payment.getReservation().getSeat().getSeatNumber(),
                  payment.getReservation().getTicketType().name(),
                  payment.getReservation().getPriceSnapshot(),
                  payment.getReservation().getBasePriceSnapshot(),
                  payment.getReservation().getDiscountAmountSnapshot(),
                  payment.getReservation().getPromotionCode(),
                  payment.getReservation().getPromotionDiscountAmountSnapshot(),
                  payment.getAmount(),
                  "Payment succeeded"));
      requireAccepted(response, "ticket-service issue");
      return toIssueResult(response);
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

  private PaymentTicketResult toIssueResult(ExternalTicketOperationResponse response) {
    if (response.ticketNumber() == null
        || response.ticketNumber().isBlank()
        || response.reservationId() == null
        || response.status() == null
        || response.status().isBlank()) {
      throw new BusinessException(
          CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE,
          "ticket-service issue returned incomplete ticket data");
    }
    return new PaymentTicketResult(
        response.ticketId(), response.ticketNumber(), response.reservationId(), response.status());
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
