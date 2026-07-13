package com.ticketwar.paymentservice.payment.repository;

import com.ticketwar.paymentservice.payment.dto.PaymentSnapshotUpsertRequestDto;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentCommandStore {

  Optional<PaymentRecord> findByPaymentRequestId(String paymentRequestId);

  Optional<PaymentRecord> findByPaymentRequestIdForUpdate(String paymentRequestId);

  Optional<PaymentRecord> findByIdempotencyKey(String idempotencyKey);

  void lockIdempotencyKey(String idempotencyKey);

  List<PaymentRecord> findByPaymentRequestIds(java.util.Collection<String> paymentRequestIds);

  List<PaymentRecord> findRefundableByUser(Long userId, Long gameId, OffsetDateTime now);

  PaymentRecord upsertSnapshot(PaymentSnapshotUpsertRequestDto request, OffsetDateTime syncedAt);

  PaymentRecord insertEntry(PaymentEntryCreateCommand command);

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
