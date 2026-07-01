package com.ticketwar.backend.account.service;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import com.ticketwar.backend.notification.service.EmailNotificationMessage;
import com.ticketwar.backend.notification.service.NotificationEmailSender;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class PasswordResetEmailServiceTest {

  @Test
  void sendResetToken_shouldSkip_whenEmailDisabled() {
    NotificationEmailSender sender = Mockito.mock(NotificationEmailSender.class);
    NotificationEmailProperties properties = new NotificationEmailProperties();
    properties.setEnabled(false);
    PasswordResetEmailService service = new PasswordResetEmailService(sender, properties);

    service.sendResetToken("fan@example.com", "reset-token", 900);

    verify(sender, never()).send(Mockito.any(EmailNotificationMessage.class));
  }

  @Test
  void sendResetToken_shouldSendEmail_whenEmailEnabled() {
    NotificationEmailSender sender = Mockito.mock(NotificationEmailSender.class);
    NotificationEmailProperties properties = new NotificationEmailProperties();
    properties.setEnabled(true);
    properties.setSubjectPrefix("[Ticket War]");
    PasswordResetEmailService service = new PasswordResetEmailService(sender, properties);

    service.sendResetToken("fan@example.com", "reset-token", 900);

    verify(sender)
        .send(
            argThat(
                message ->
                    message.to().equals("fan@example.com")
                        && message.subject().contains("비밀번호 재설정")
                        && message.body().contains("reset-token")));
  }
}
