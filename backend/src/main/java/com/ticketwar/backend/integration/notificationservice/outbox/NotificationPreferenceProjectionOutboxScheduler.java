package com.ticketwar.backend.integration.notificationservice.outbox;

import com.ticketwar.backend.integration.notificationservice.ExternalNotificationServiceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationPreferenceProjectionOutboxScheduler {

  private static final Logger log =
      LoggerFactory.getLogger(NotificationPreferenceProjectionOutboxScheduler.class);

  private final ExternalNotificationServiceProperties notificationProperties;
  private final NotificationPreferenceProjectionOutboxProcessor processor;

  public NotificationPreferenceProjectionOutboxScheduler(
      ExternalNotificationServiceProperties notificationProperties,
      NotificationPreferenceProjectionOutboxProcessor processor) {
    this.notificationProperties = notificationProperties;
    this.processor = processor;
  }

  @Scheduled(fixedDelayString = "${app.notification.preference-outbox.scan-ms:15000}")
  public void process() {
    if (!notificationProperties.isPreferenceSyncEnabled()) {
      return;
    }
    try {
      int recovered = processor.recoverTimedOutProcessing();
      int processed = processor.processDue();
      if (recovered > 0 || processed > 0) {
        log.info(
            "Notification preference projection outbox processed: recovered={}, processed={}",
            recovered,
            processed);
      }
    } catch (RuntimeException exception) {
      log.warn(
          "Notification preference projection outbox scan failed: reason={}",
          exception.getMessage());
    }
  }
}
