package com.ticketwar.backend.payment.event.service;

import com.ticketwar.backend.payment.event.config.PaymentDomainEventOutboxProperties;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventOutbox;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventStatus;
import com.ticketwar.backend.payment.event.repository.PaymentDomainEventOutboxRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentDomainEventOutboxFailureRecorder {

  private final PaymentDomainEventOutboxRepository outboxRepository;
  private final PaymentDomainEventOutboxProperties properties;
  private final Clock clock;

  public PaymentDomainEventOutboxFailureRecorder(
      PaymentDomainEventOutboxRepository outboxRepository,
      PaymentDomainEventOutboxProperties properties,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void recordFailure(Long outboxId, RuntimeException failure) {
    if (outboxId == null) {
      return;
    }
    PaymentDomainEventOutbox outbox = outboxRepository.findByIdForUpdate(outboxId).orElse(null);
    if (outbox == null
        || outbox.getStatus() == PaymentDomainEventStatus.PROCESSED
        || outbox.getStatus() == PaymentDomainEventStatus.DEAD_LETTER) {
      return;
    }
    outbox.markFailed(
        failureMessage(failure),
        OffsetDateTime.now(clock),
        properties.getMaxRetryCount(),
        properties.getRetryDelaySeconds());
  }

  private String failureMessage(RuntimeException failure) {
    if (failure == null) {
      return "Payment domain event processing failed.";
    }
    Throwable cause = failure;
    while (cause.getCause() != null && cause.getCause() != cause) {
      cause = cause.getCause();
    }
    return cause.getMessage() == null || cause.getMessage().isBlank()
        ? failure.getClass().getSimpleName()
        : cause.getMessage();
  }
}
