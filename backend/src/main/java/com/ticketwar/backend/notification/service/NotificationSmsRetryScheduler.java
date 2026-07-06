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
public class NotificationSmsRetryScheduler {

  private static final Logger log = LoggerFactory.getLogger(NotificationSmsRetryScheduler.class);

  private final NotificationSmsDeliveryService notificationSmsDeliveryService;

  public NotificationSmsRetryScheduler(
      NotificationSmsDeliveryService notificationSmsDeliveryService) {
    this.notificationSmsDeliveryService = notificationSmsDeliveryService;
  }

  @Scheduled(fixedDelayString = "${app.notification.sms.retry-scan-ms:60000}")
  public void retryDueSms() {
    int retryCount = notificationSmsDeliveryService.retryDueSms();
    if (retryCount > 0) {
      log.info("Retried notification SMS: count={}", retryCount);
    }
  }
}
