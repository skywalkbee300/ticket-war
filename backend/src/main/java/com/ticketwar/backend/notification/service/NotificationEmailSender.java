package com.ticketwar.backend.notification.service;

public interface NotificationEmailSender {

  void send(EmailNotificationMessage message);
}
