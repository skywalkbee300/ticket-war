package com.ticketwar.notificationservice.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LocalLoggingNotificationSmsSender implements NotificationSmsSender {

  private static final Logger log =
      LoggerFactory.getLogger(LocalLoggingNotificationSmsSender.class);

  @Override
  public void send(SmsNotificationMessage message) {
    log.info("Mock SMS notification sent: to={}, body={}", message.to(), message.body());
  }
}
