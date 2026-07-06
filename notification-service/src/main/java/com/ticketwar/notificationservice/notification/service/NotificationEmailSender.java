package com.ticketwar.notificationservice.notification.service;

public interface NotificationEmailSender {

  void send(EmailNotificationMessage message);
}
