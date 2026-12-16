package com.ticketwar.paymentservice.saga;

import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentSagaStore {
  void start(PaymentRecord payment, OffsetDateTime now);

  Optional<PaymentSagaRecord> findByPaymentRequestId(String paymentRequestId);

  Optional<PaymentSagaRecord> findByReservationId(Long reservationId);

  List<PaymentSagaRecord> findRecent(PaymentSagaStatus status, int limit);

  List<PaymentSagaRecord> findStaleActive(OffsetDateTime staleBefore, int limit);

  boolean claimEvent(
      String eventId, String eventType, String payloadJson, OffsetDateTime now, String leaseToken);

  boolean claimRetry(String eventId, OffsetDateTime now, String leaseToken);

  boolean isEventProcessed(String eventId);

  void markEventProcessed(
      String eventId, String paymentRequestId, OffsetDateTime now, String leaseToken);

  void markEventFailed(
      String eventId, String paymentRequestId, String error, OffsetDateTime now, String leaseToken);

  void markWaitingTicket(
      String paymentRequestId,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now);

  void markCompleted(
      String paymentRequestId,
      String ticketNumber,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now);

  void markCompensating(
      String paymentRequestId,
      String failureService,
      String reason,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now);

  void markCompensated(String paymentRequestId, OffsetDateTime now);

  void markManualRequired(
      String paymentRequestId,
      String failureService,
      String reason,
      String eventId,
      String eventType,
      String payload,
      OffsetDateTime now);
}
