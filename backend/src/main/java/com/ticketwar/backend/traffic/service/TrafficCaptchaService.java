package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import org.springframework.stereotype.Service;

@Service
public class TrafficCaptchaService {

  private final TrafficGuardProperties properties;
  private final TrafficCaptchaVerificationClient verificationClient;

  public TrafficCaptchaService(
      TrafficGuardProperties properties, TrafficCaptchaVerificationClient verificationClient) {
    this.properties = properties;
    this.verificationClient = verificationClient;
  }

  public void verifyToken(String captchaToken, String clientIp) {
    if (!properties.isCaptchaEnabled()) {
      return;
    }

    if (captchaToken == null || captchaToken.isBlank()) {
      throw new BusinessException(TrafficErrorCode.CAPTCHA_REQUIRED);
    }

    String captchaSecret = properties.getCaptchaSecret();
    if (captchaSecret == null || captchaSecret.isBlank()) {
      throw new BusinessException(TrafficErrorCode.CAPTCHA_VERIFY_FAILED);
    }

    try {
      boolean verified =
          verificationClient.verify(
              properties.getCaptchaVerifyUrl(), captchaSecret, captchaToken, clientIp);
      if (!verified) {
        throw new BusinessException(TrafficErrorCode.CAPTCHA_INVALID);
      }
    } catch (BusinessException exception) {
      throw exception;
    } catch (RuntimeException exception) {
      throw new BusinessException(TrafficErrorCode.CAPTCHA_VERIFY_FAILED);
    }
  }
}
