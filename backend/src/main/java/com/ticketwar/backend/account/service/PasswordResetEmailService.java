package com.ticketwar.backend.account.service;

import com.ticketwar.backend.notification.config.NotificationEmailProperties;
import com.ticketwar.backend.notification.service.EmailNotificationMessage;
import com.ticketwar.backend.notification.service.NotificationEmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetEmailService {

  private static final Logger log = LoggerFactory.getLogger(PasswordResetEmailService.class);

  private final NotificationEmailSender notificationEmailSender;
  private final NotificationEmailProperties emailProperties;

  public PasswordResetEmailService(
      NotificationEmailSender notificationEmailSender,
      NotificationEmailProperties emailProperties) {
    this.notificationEmailSender = notificationEmailSender;
    this.emailProperties = emailProperties;
  }

  public void sendResetToken(String email, String resetToken, long expiresInSeconds) {
    if (!emailProperties.isEnabled()) {
      log.info("Password reset email skipped because email delivery is disabled.");
      return;
    }

    notificationEmailSender.send(
        new EmailNotificationMessage(
            email,
            emailProperties.getSubjectPrefix() + " 비밀번호 재설정 안내",
            """
            비밀번호 재설정 요청이 접수되었습니다.

            아래 재설정 토큰을 로그인 화면의 비밀번호 재설정 영역에 입력해 주세요.

            재설정 토큰: %s
            유효 시간: %d분

            본인이 요청하지 않았다면 이 메일을 무시해 주세요.
            """
                .formatted(resetToken, Math.max(1, expiresInSeconds / 60))));
  }
}
