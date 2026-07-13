package com.ticketwar.paymentservice.saga;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PaymentSagaWatchdog {

  private final PaymentSagaStore sagaStore;
  private final PaymentSagaWatchdogProperties properties;
  private final Clock clock;

  public PaymentSagaWatchdog(
      PaymentSagaStore sagaStore, PaymentSagaWatchdogProperties properties, Clock clock) {
    this.sagaStore = sagaStore;
    this.properties = properties;
    this.clock = clock;
  }

  @Scheduled(fixedDelayString = "${app.msa.saga.watchdog.poll-ms:30000}")
  @Transactional
  public void detectStaleSagas() {
    if (!properties.isEnabled()) {
      return;
    }
    OffsetDateTime now = OffsetDateTime.now(clock);
    OffsetDateTime staleBefore = now.minusSeconds(Math.max(1, properties.getStaleAfterSeconds()));
    int batchSize = Math.max(1, Math.min(properties.getBatchSize(), 500));
    for (PaymentSagaRecord saga : sagaStore.findStaleActive(staleBefore, batchSize)) {
      sagaStore.markManualRequired(
          saga.paymentRequestId(),
          "saga-watchdog",
          "Saga timed out at step " + saga.currentStep(),
          saga.lastEventId(),
          saga.lastEventType(),
          saga.lastEventPayload(),
          now);
    }
  }
}
