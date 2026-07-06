package com.ticketwar.notificationservice.notification.service;

import com.ticketwar.notificationservice.config.NotificationEmailProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class SmtpNotificationEmailSender implements NotificationEmailSender {

  private final ObjectProvider<JavaMailSender> javaMailSenderProvider;
  private final NotificationEmailProperties properties;

  public SmtpNotificationEmailSender(
      ObjectProvider<JavaMailSender> javaMailSenderProvider,
      NotificationEmailProperties properties) {
    this.javaMailSenderProvider = javaMailSenderProvider;
    this.properties = properties;
  }

  @Override
  public void send(EmailNotificationMessage message) {
    JavaMailSender javaMailSender = javaMailSenderProvider.getIfAvailable();
    if (javaMailSender == null) {
      throw new IllegalStateException("JavaMailSender is not configured.");
    }

    SimpleMailMessage mailMessage = new SimpleMailMessage();
    mailMessage.setFrom(properties.getFrom());
    if (properties.getReplyTo() != null && !properties.getReplyTo().isBlank()) {
      mailMessage.setReplyTo(properties.getReplyTo());
    }
    mailMessage.setTo(message.to());
    mailMessage.setSubject(message.subject());
    mailMessage.setText(message.body());
    javaMailSender.send(mailMessage);
  }
}
