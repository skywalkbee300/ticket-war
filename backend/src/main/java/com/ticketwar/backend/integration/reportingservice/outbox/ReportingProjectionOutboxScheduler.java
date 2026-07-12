package com.ticketwar.backend.integration.reportingservice.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReportingProjectionOutboxScheduler {

  private static final Logger log =
      LoggerFactory.getLogger(ReportingProjectionOutboxScheduler.class);

  private final ReportingProjectionOutboxProcessor processor;

  public ReportingProjectionOutboxScheduler(ReportingProjectionOutboxProcessor processor) {
    this.processor = processor;
  }

  @Scheduled(fixedDelayString = "${app.reporting.projection-outbox.scan-ms:15000}")
  public void process() {
    try {
      int recovered = processor.recoverTimedOutProcessing();
      int processed = processor.processDue();
      if (recovered > 0 || processed > 0) {
        log.info(
            "Reporting projection outbox processed: recovered={}, processed={}",
            recovered,
            processed);
      }
    } catch (RuntimeException exception) {
      log.warn("Reporting projection outbox scan failed: reason={}", exception.getMessage());
    }
  }
}
