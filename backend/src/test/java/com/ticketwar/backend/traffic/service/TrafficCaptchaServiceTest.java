package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TrafficCaptchaServiceTest {

  @Mock private TrafficCaptchaVerificationClient verificationClient;

  private TrafficGuardProperties properties;
  private TrafficCaptchaService service;

  @BeforeEach
  void setUp() {
    properties = new TrafficGuardProperties();
    properties.setCaptchaEnabled(true);
    properties.setCaptchaSecret("captcha-secret");
    properties.setCaptchaVerifyUrl("https://hcaptcha.com/siteverify");
    service = new TrafficCaptchaService(properties, verificationClient);
  }

  @Test
  void verifyToken_shouldPass_whenCaptchaDisabled() {
    properties.setCaptchaEnabled(false);

    assertDoesNotThrow(() -> service.verifyToken(null, "1.1.1.1"));
  }

  @Test
  void verifyToken_shouldThrowRequired_whenTokenMissing() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyToken(null, "1.1.1.1"));

    assertEquals(TrafficErrorCode.CAPTCHA_REQUIRED, exception.getErrorCode());
  }

  @Test
  void verifyToken_shouldThrowInvalid_whenVerifyReturnsFalse() {
    when(verificationClient.verify(
            "https://hcaptcha.com/siteverify", "captcha-secret", "token-1", "1.1.1.1"))
        .thenReturn(false);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyToken("token-1", "1.1.1.1"));

    assertEquals(TrafficErrorCode.CAPTCHA_INVALID, exception.getErrorCode());
  }

  @Test
  void verifyToken_shouldThrowVerifyFailed_whenClientThrows() {
    when(verificationClient.verify(
            "https://hcaptcha.com/siteverify", "captcha-secret", "token-1", "1.1.1.1"))
        .thenThrow(new IllegalStateException("network error"));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyToken("token-1", "1.1.1.1"));

    assertEquals(TrafficErrorCode.CAPTCHA_VERIFY_FAILED, exception.getErrorCode());
  }

  @Test
  void verifyToken_shouldCallClient_whenValid() {
    when(verificationClient.verify(
            "https://hcaptcha.com/siteverify", "captcha-secret", "token-1", "1.1.1.1"))
        .thenReturn(true);

    assertDoesNotThrow(() -> service.verifyToken("token-1", "1.1.1.1"));
    verify(verificationClient)
        .verify("https://hcaptcha.com/siteverify", "captcha-secret", "token-1", "1.1.1.1");
  }
}
