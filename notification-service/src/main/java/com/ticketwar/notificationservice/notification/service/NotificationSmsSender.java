package com.ticketwar.notificationservice.notification.service;

public interface NotificationSmsSender {

  void send(SmsNotificationMessage message);
}
