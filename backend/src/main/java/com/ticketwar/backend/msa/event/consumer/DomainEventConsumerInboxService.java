package com.ticketwar.backend.msa.event.consumer;

import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DomainEventConsumerInboxService {

  private final DomainEventConsumerInboxRepository inboxRepository;
  private final Clock clock;

  public DomainEventConsumerInboxService(
      DomainEventConsumerInboxRepository inboxRepository, Clock clock) {
    this.inboxRepository = inboxRepository;
    this.clock = clock;
  }

  @Transactional(noRollbackFor = RuntimeException.class)
  public void process(PaymentDomainEventPayload payload, String consumerName, Runnable action) {
    if (payload == null || isBlank(consumerName) || action == null) {
      return;
    }
    String eventId = eventIdentity(payload);
    if (isBlank(eventId)) {
      action.run();
      return;
    }

    OffsetDateTime now = now();
    DomainEventConsumerInbox inbox =
        inboxRepository
            .findByEventIdAndConsumerNameForUpdate(eventId, consumerName)
            .orElseGet(() -> newInbox(payload, consumerName, eventId, now));
    if (inbox.isProcessed()) {
      return;
    }

    inbox.markProcessing(now);
    try {
      action.run();
      inbox.markProcessed(now());
    } catch (RuntimeException exception) {
      inbox.markFailed(exception.getMessage(), now());
      throw exception;
    }
  }

  private DomainEventConsumerInbox newInbox(
      PaymentDomainEventPayload payload,
      String consumerName,
      String eventId,
      OffsetDateTime createdAt) {
    return inboxRepository.save(
        new DomainEventConsumerInbox(
            eventId,
            payload.eventType(),
            payload.eventVersion(),
            payload.dedupeKey(),
            consumerName,
            createdAt));
  }

  private String eventIdentity(PaymentDomainEventPayload payload) {
    if (!isBlank(payload.eventId())) {
      return payload.eventId();
    }
    return payload.dedupeKey();
  }

  private boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
