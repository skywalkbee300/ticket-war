package com.ticketwar.backend.notification.service;

public interface NotificationSmsSender {

  void send(SmsNotificationMessage message);
}
