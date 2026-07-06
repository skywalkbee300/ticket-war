package com.ticketwar.backend.notification.outbox.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    prefix = "app.notification.request-outbox",
    name = "local-processing-enabled",
    havingValue = "true",
    matchIfMissing = true)
public class NotificationRequestOutboxScheduler {

  private static final Logger log =
      LoggerFactory.getLogger(NotificationRequestOutboxScheduler.class);

  private final NotificationRequestOutboxProcessor outboxProcessor;

  public NotificationRequestOutboxScheduler(NotificationRequestOutboxProcessor outboxProcessor) {
    this.outboxProcessor = outboxProcessor;
  }

  @Scheduled(fixedDelayString = "${app.notification.request-outbox.scan-ms:15000}")
  public void processDueRequests() {
    int processedCount = outboxProcessor.processDue();
    if (processedCount > 0) {
      log.info("Processed notification request outbox: count={}", processedCount);
    }
  }
}
