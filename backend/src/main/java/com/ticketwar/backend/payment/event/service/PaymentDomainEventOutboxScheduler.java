package com.ticketwar.backend.payment.event.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PaymentDomainEventOutboxScheduler {

  private static final Logger log =
      LoggerFactory.getLogger(PaymentDomainEventOutboxScheduler.class);

  private final PaymentDomainEventOutboxProcessor outboxProcessor;

  public PaymentDomainEventOutboxScheduler(PaymentDomainEventOutboxProcessor outboxProcessor) {
    this.outboxProcessor = outboxProcessor;
  }

  @Scheduled(fixedDelayString = "${app.payment.event-outbox.scan-ms:15000}")
  public void processDueEvents() {
    int processedCount = outboxProcessor.processDue();
    if (processedCount > 0) {
      log.info("Processed payment domain event outbox: count={}", processedCount);
    }
  }
}
