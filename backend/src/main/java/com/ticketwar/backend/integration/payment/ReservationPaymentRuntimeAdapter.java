package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationOperationRequest;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationPaymentEventRequest;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationServiceClient;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationSnapshotResponse;
import com.ticketwar.backend.integration.reservationservice.ExternalReservationSnapshotUpsertRequest;
import com.ticketwar.backend.payment.entity.Payment;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Primary
@Component
public class ReservationPaymentRuntimeAdapter implements ReservationPaymentPort {

  private final MsaRuntimeProperties msaRuntimeProperties;
  private final ReservationPaymentAdapter localAdapter;
  private final ExternalReservationServiceClient externalReservationServiceClient;

  public ReservationPaymentRuntimeAdapter(
      MsaRuntimeProperties msaRuntimeProperties,
      ReservationPaymentAdapter localAdapter,
      ExternalReservationServiceClient externalReservationServiceClient) {
    this.msaRuntimeProperties = msaRuntimeProperties;
    this.localAdapter = localAdapter;
    this.externalReservationServiceClient = externalReservationServiceClient;
  }

  @Override
  public PaymentReservationTransitionResult confirmForPaymentSuccess(Payment payment) {
    if (!msaRuntimeProperties.isReservationEnabled()) {
      return localAdapter.confirmForPaymentSuccess(payment);
    }
    handlePaymentEvent(payment, "payment.succeeded.v1", null);
    PaymentReservationTransitionResult result = snapshot(payment);
    localAdapter.confirmForPaymentSuccess(payment);
    return result;
  }

  @Override
  public PaymentReservationTransitionResult expireForPaymentHoldExpired(Payment payment) {
    if (!msaRuntimeProperties.isReservationEnabled()) {
      return localAdapter.expireForPaymentHoldExpired(payment);
    }
    try {
      syncExternalSnapshot(payment);
      externalReservationServiceClient.expire(
          payment.getReservation().getId(),
          new ExternalReservationOperationRequest(
              eventId("reservation-expired"), "Payment hold expired", "PAYMENT"));
      PaymentReservationTransitionResult result = snapshot(payment);
      localAdapter.expireForPaymentHoldExpired(payment);
      return result;
    } catch (RestClientException exception) {
      throw upstreamUnavailable("reservation-service expire failed", exception);
    }
  }

  @Override
  public PaymentReservationTransitionResult failForPaymentFailure(Payment payment) {
    if (!msaRuntimeProperties.isReservationEnabled()) {
      return localAdapter.failForPaymentFailure(payment);
    }
    handlePaymentEvent(payment, "payment.failed.v1", payment.getFailReason());
    PaymentReservationTransitionResult result = snapshot(payment);
    localAdapter.failForPaymentFailure(payment);
    return result;
  }

  @Override
  public PaymentReservationTransitionResult cancelForPaymentCancellation(Payment payment) {
    if (!msaRuntimeProperties.isReservationEnabled()) {
      return localAdapter.cancelForPaymentCancellation(payment);
    }
    handlePaymentEvent(payment, "payment.refund.completed.v1", payment.getFailReason());
    PaymentReservationTransitionResult result = snapshot(payment);
    localAdapter.cancelForPaymentCancellation(payment);
    return result;
  }

  @Override
  public boolean isHoldExpired(Payment payment, OffsetDateTime now) {
    if (!msaRuntimeProperties.isReservationEnabled()) {
      return localAdapter.isHoldExpired(payment, now);
    }
    ExternalReservationSnapshotResponse snapshot = externalSnapshot(payment);
    return snapshot.holdExpiresAt() != null && !snapshot.holdExpiresAt().isAfter(now);
  }

  @Override
  public boolean isSeatHeldForPayment(Payment payment) {
    if (!msaRuntimeProperties.isReservationEnabled()) {
      return localAdapter.isSeatHeldForPayment(payment);
    }
    ExternalReservationSnapshotResponse snapshot = externalSnapshot(payment);
    return "HELD".equals(snapshot.seatStatus()) && "PAYMENT_PENDING".equals(snapshot.status());
  }

  @Override
  public PaymentReservationTransitionResult snapshot(Payment payment) {
    if (!msaRuntimeProperties.isReservationEnabled()) {
      return localAdapter.snapshot(payment);
    }
    return toTransitionResult(externalSnapshot(payment));
  }

  private void handlePaymentEvent(Payment payment, String eventType, String reason) {
    try {
      syncExternalSnapshot(payment);
      externalReservationServiceClient.handlePaymentEvent(
          new ExternalReservationPaymentEventRequest(
              eventId("payment-event"),
              eventType,
              payment.getPaymentRequestId(),
              payment.getReservation().getId(),
              reason));
    } catch (RestClientException exception) {
      throw upstreamUnavailable("reservation-service payment event failed", exception);
    }
  }

  private ExternalReservationSnapshotResponse externalSnapshot(Payment payment) {
    try {
      syncExternalSnapshot(payment);
      return externalReservationServiceClient.getReservation(payment.getReservation().getId());
    } catch (RestClientException exception) {
      throw upstreamUnavailable("reservation-service snapshot failed", exception);
    }
  }

  private void syncExternalSnapshot(Payment payment) {
    var reservation = payment.getReservation();
    var seat = reservation.getSeat();
    externalReservationServiceClient.syncSnapshot(
        new ExternalReservationSnapshotUpsertRequest(
            reservation.getId(),
            reservation.getUserId(),
            reservation.getGame().getId(),
            seat.getId(),
            reservation.getStatus().name(),
            seat.getStatus().name(),
            reservation.getHoldExpiresAt(),
            reservation.getConfirmedAt(),
            reservation.getCancelledAt(),
            reservation.getFailureReason(),
            reservation.getBookingChannel().name(),
            reservation.getBookingAudienceType().name(),
            reservation.getPriceSnapshot(),
            reservation.getTicketType().name(),
            reservation.getDeliveryMethod().name()));
  }

  private PaymentReservationTransitionResult toTransitionResult(
      ExternalReservationSnapshotResponse snapshot) {
    return new PaymentReservationTransitionResult(
        snapshot.gameId(),
        snapshot.reservationId(),
        snapshot.seatId(),
        snapshot.seatStatus(),
        snapshot.status(),
        snapshot.userId(),
        snapshot.holdExpiresAt());
  }

  private String eventId(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
  }

  private BusinessException upstreamUnavailable(String detail, RestClientException exception) {
    return new BusinessException(
        CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE, detail + ": " + exception.getMessage());
  }
}
