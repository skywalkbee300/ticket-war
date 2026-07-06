package com.ticketwar.backend.payment.event.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.payment.event.config.PaymentDomainEventOutboxProperties;
import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventOutbox;
import com.ticketwar.backend.payment.event.repository.PaymentDomainEventOutboxRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentDomainEventOutboxItemProcessor {

  private final PaymentDomainEventOutboxRepository outboxRepository;
  private final PaymentDomainEventHandler eventHandler;
  private final PaymentDomainEventOutboxProperties properties;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public PaymentDomainEventOutboxItemProcessor(
      PaymentDomainEventOutboxRepository outboxRepository,
      PaymentDomainEventHandler eventHandler,
      PaymentDomainEventOutboxProperties properties,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.eventHandler = eventHandler;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public boolean processOne(Long outboxId) {
    if (outboxId == null) {
      return false;
    }
    OffsetDateTime now = now();
    PaymentDomainEventOutbox outbox = outboxRepository.findByIdForUpdate(outboxId).orElse(null);
    if (outbox == null || !outbox.isProcessable(now)) {
      return false;
    }

    outbox.markProcessing(now);
    try {
      PaymentDomainEventPayload payload =
          objectMapper.readValue(outbox.getPayloadJson(), PaymentDomainEventPayload.class);
      eventHandler.handle(payload);
      outbox.markProcessed(now());
      return true;
    } catch (Exception exception) {
      outbox.markFailed(
          exception.getMessage(),
          now(),
          properties.getMaxRetryCount(),
          properties.getRetryDelaySeconds());
      return false;
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
