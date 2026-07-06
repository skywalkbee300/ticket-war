package com.ticketwar.backend.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    prefix = "app.notification.delivery",
    name = "local-processing-enabled",
    havingValue = "true",
    matchIfMissing = true)
public class NotificationEmailRetryScheduler {

  private static final Logger log = LoggerFactory.getLogger(NotificationEmailRetryScheduler.class);

  private final NotificationEmailDeliveryService notificationEmailDeliveryService;

  public NotificationEmailRetryScheduler(
      NotificationEmailDeliveryService notificationEmailDeliveryService) {
    this.notificationEmailDeliveryService = notificationEmailDeliveryService;
  }

  @Scheduled(fixedDelayString = "${app.notification.email.retry-scan-ms:60000}")
  public void retryDueEmails() {
    int retryCount = notificationEmailDeliveryService.retryDueEmails();
    if (retryCount > 0) {
      log.info("Retried notification emails: count={}", retryCount);
    }
  }
}
