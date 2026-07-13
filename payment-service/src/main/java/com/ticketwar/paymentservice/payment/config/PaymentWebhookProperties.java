package com.ticketwar.paymentservice.payment.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "app.payment.webhook")
public class PaymentWebhookProperties {

  private boolean enabled = true;

  @NotBlank private String signatureHeader = "X-Payment-Webhook-Signature";
  @NotBlank private String timestampHeader = "X-Payment-Webhook-Timestamp";
  @Positive private long timestampToleranceSeconds = 300;
  @NotBlank private String secret = "change-this-payment-webhook-secret";

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getSignatureHeader() {
    return signatureHeader;
  }

  public void setSignatureHeader(String signatureHeader) {
    this.signatureHeader = signatureHeader;
  }

  public String getTimestampHeader() {
    return timestampHeader;
  }

  public void setTimestampHeader(String timestampHeader) {
    this.timestampHeader = timestampHeader;
  }

  public long getTimestampToleranceSeconds() {
    return timestampToleranceSeconds;
  }

  public void setTimestampToleranceSeconds(long timestampToleranceSeconds) {
    this.timestampToleranceSeconds = timestampToleranceSeconds;
  }

  public String getSecret() {
    return secret;
  }

  public void setSecret(String secret) {
    this.secret = secret;
  }
}
