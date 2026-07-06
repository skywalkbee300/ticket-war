package com.ticketwar.paymentservice.payment.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface PaymentCommandStore {

  Optional<PaymentRecord> findByPaymentRequestId(String paymentRequestId);

  Optional<PaymentRecord> findByPaymentRequestIdForUpdate(String paymentRequestId);

  PaymentRecord updatePayment(String paymentRequestId, PaymentUpdateCommand command);

  boolean insertWebhookProcessingEvent(
      String eventId, String paymentRequestId, String eventType, OffsetDateTime receivedAt);

  void markWebhookProcessed(String eventId, OffsetDateTime processedAt, String ignoredReason);

  void markWebhookFailed(String eventId, OffsetDateTime failedAt, String failureReason);

  void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      String paymentRequestId,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt);
}
