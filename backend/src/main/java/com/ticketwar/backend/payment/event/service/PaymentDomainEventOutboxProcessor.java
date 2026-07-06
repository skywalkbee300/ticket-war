package com.ticketwar.backend.payment.event.service;

import com.ticketwar.backend.payment.event.config.PaymentDomainEventOutboxProperties;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventStatus;
import com.ticketwar.backend.payment.event.repository.PaymentDomainEventOutboxRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentDomainEventOutboxProcessor {

  private static final List<PaymentDomainEventStatus> DUE_STATUSES =
      List.of(PaymentDomainEventStatus.PENDING, PaymentDomainEventStatus.FAILED);

  private final PaymentDomainEventOutboxRepository outboxRepository;
  private final PaymentDomainEventOutboxItemProcessor itemProcessor;
  private final PaymentDomainEventOutboxProperties properties;
  private final Clock clock;

  public PaymentDomainEventOutboxProcessor(
      PaymentDomainEventOutboxRepository outboxRepository,
      PaymentDomainEventOutboxItemProcessor itemProcessor,
      PaymentDomainEventOutboxProperties properties,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.itemProcessor = itemProcessor;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public int processDue() {
    OffsetDateTime now = now();
    List<Long> outboxIds =
        outboxRepository.findDueIds(
            DUE_STATUSES, now, PageRequest.of(0, Math.max(1, properties.getBatchSize())));
    int processedCount = 0;
    for (Long outboxId : outboxIds) {
      if (itemProcessor.processOne(outboxId)) {
        processedCount++;
      }
    }
    return processedCount;
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
