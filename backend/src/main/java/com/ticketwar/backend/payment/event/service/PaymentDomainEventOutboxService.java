package com.ticketwar.backend.payment.event.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventOutbox;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventType;
import com.ticketwar.backend.payment.event.repository.PaymentDomainEventOutboxRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class PaymentDomainEventOutboxService implements PaymentDomainEventPublisher {

  private final PaymentDomainEventOutboxRepository outboxRepository;
  private final PaymentDomainEventOutboxItemProcessor itemProcessor;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public PaymentDomainEventOutboxService(
      PaymentDomainEventOutboxRepository outboxRepository,
      PaymentDomainEventOutboxItemProcessor itemProcessor,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.itemProcessor = itemProcessor;
    this.clock = clock;
  }

  @Override
  @Transactional
  public void publishPaymentSucceeded(Payment payment, String traceId) {
    publish(PaymentDomainEventType.PAYMENT_SUCCEEDED, payment, null, null, null, traceId);
  }

  @Override
  @Transactional
  public void publishPaymentFailed(Payment payment, String reason, String traceId) {
    publish(PaymentDomainEventType.PAYMENT_FAILED, payment, reason, null, null, traceId);
  }

  @Override
  @Transactional
  public void publishPaymentRefundCompleted(
      Payment payment, String reason, String actorType, Long actorId, String traceId) {
    publish(
        PaymentDomainEventType.PAYMENT_REFUND_COMPLETED,
        payment,
        reason,
        actorType,
        actorId,
        traceId);
  }

  private void publish(
      PaymentDomainEventType eventType,
      Payment payment,
      String reason,
      String actorType,
      Long actorId,
      String traceId) {
    if (payment == null || payment.getPaymentRequestId() == null) {
      return;
    }
    String dedupeKey = toDedupeKey(eventType, payment.getPaymentRequestId());
    if (outboxRepository.existsByDedupeKey(dedupeKey)) {
      return;
    }

    OffsetDateTime occurredAt = now();
    PaymentDomainEventPayload payload =
        toPayload(eventType, payment, reason, actorType, actorId, dedupeKey, traceId, occurredAt);
    try {
      PaymentDomainEventOutbox saved =
          outboxRepository.save(
              new PaymentDomainEventOutbox(
                  payload.eventId(),
                  payload.eventType(),
                  payload.eventVersion(),
                  payload.paymentRequestId(),
                  payload.dedupeKey(),
                  toPayloadJson(payload),
                  occurredAt));
      scheduleProcessingAfterCommit(saved.getId());
    } catch (DataIntegrityViolationException ignored) {
      // Duplicate domain events are safe: dedupeKey is the payment outcome identity.
    }
  }

  private PaymentDomainEventPayload toPayload(
      PaymentDomainEventType eventType,
      Payment payment,
      String reason,
      String actorType,
      Long actorId,
      String dedupeKey,
      String traceId,
      OffsetDateTime occurredAt) {
    Reservation reservation = payment.getReservation();
    return new PaymentDomainEventPayload(
        UUID.randomUUID().toString(),
        eventType.eventType(),
        eventType.version(),
        occurredAt,
        payment.getId(),
        payment.getPaymentRequestId(),
        reservation == null ? null : reservation.getId(),
        reservation == null ? null : reservation.getGame().getId(),
        reservation == null ? null : reservation.getSeat().getId(),
        reservation == null ? null : reservation.getUserId(),
        payment.getAmount(),
        payment.getStatus().name(),
        payment.getBookingChannel().name(),
        normalize(reason),
        normalize(actorType),
        actorId,
        dedupeKey,
        normalize(traceId));
  }

  private String toPayloadJson(PaymentDomainEventPayload payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException exception) {
      throw new IllegalArgumentException("Payment domain event payload cannot be serialized.");
    }
  }

  private String toDedupeKey(PaymentDomainEventType eventType, String paymentRequestId) {
    String outcome =
        switch (eventType) {
          case PAYMENT_SUCCEEDED -> "succeeded";
          case PAYMENT_FAILED -> "failed";
          case PAYMENT_REFUND_COMPLETED -> "refund-completed";
        };
    return "payment:" + paymentRequestId + ":" + outcome + ":v" + eventType.version();
  }

  private void scheduleProcessingAfterCommit(Long outboxId) {
    if (outboxId == null) {
      return;
    }
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      itemProcessor.processOne(outboxId);
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            itemProcessor.processOne(outboxId);
          }
        });
  }

  private String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
