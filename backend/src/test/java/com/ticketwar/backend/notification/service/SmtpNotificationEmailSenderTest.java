package com.ticketwar.backend.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class SmtpNotificationEmailSenderTest {

  @Mock private ObjectProvider<JavaMailSender> javaMailSenderProvider;
  @Mock private JavaMailSender javaMailSender;

  private NotificationEmailProperties properties;
  private SmtpNotificationEmailSender sender;

  @BeforeEach
  void setUp() {
    properties = new NotificationEmailProperties();
    properties.setFrom("noreply@example.com");
    properties.setReplyTo("support@example.com");
    sender = new SmtpNotificationEmailSender(javaMailSenderProvider, properties);
  }

  @Test
  void send_shouldBuildSimpleMailMessage() {
    when(javaMailSenderProvider.getIfAvailable()).thenReturn(javaMailSender);

    sender.send(new EmailNotificationMessage("user@example.com", "결제 완료", "본문"));

    ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(javaMailSender).send(captor.capture());
    SimpleMailMessage message = captor.getValue();
    assertEquals("noreply@example.com", message.getFrom());
    assertEquals("support@example.com", message.getReplyTo());
    assertEquals("user@example.com", message.getTo()[0]);
    assertEquals("결제 완료", message.getSubject());
    assertEquals("본문", message.getText());
  }

  @Test
  void send_shouldThrowWhenJavaMailSenderIsMissing() {
    when(javaMailSenderProvider.getIfAvailable()).thenReturn(null);

    IllegalStateException exception =
        assertThrows(
            IllegalStateException.class,
            () -> sender.send(new EmailNotificationMessage("user@example.com", "제목", "본문")));

    assertEquals("JavaMailSender is not configured.", exception.getMessage());
  }
}
