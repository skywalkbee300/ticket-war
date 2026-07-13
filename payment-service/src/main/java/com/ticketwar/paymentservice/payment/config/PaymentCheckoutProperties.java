package com.ticketwar.paymentservice.payment.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Validated
@Component
@ConfigurationProperties(prefix = "app.payment.checkout")
public class PaymentCheckoutProperties {
  @Positive private long ttlSeconds = 480;
  @NotBlank private String tokenSecret = "change-this-payment-checkout-token-secret";
  @NotBlank private String provider = "TICKET_WAR_SANDBOX";
  @NotBlank private String frontendBaseUrl = "http://localhost:5173";
  @NotBlank private String sandboxPath = "/payments/checkout/sandbox";
  @NotBlank private String callbackPath = "/payments/checkout";
  @NotBlank private String liveCheckoutBaseUrl = "http://localhost:5173/payments/checkout";

  public long getTtlSeconds() {
    return ttlSeconds;
  }

  public void setTtlSeconds(long value) {
    ttlSeconds = value;
  }

  public String getTokenSecret() {
    return tokenSecret;
  }

  public void setTokenSecret(String value) {
    tokenSecret = value;
  }

  public String getProvider() {
    return provider;
  }

  public void setProvider(String value) {
    provider = value;
  }

  public String getFrontendBaseUrl() {
    return frontendBaseUrl;
  }

  public void setFrontendBaseUrl(String value) {
    frontendBaseUrl = value;
  }

  public String getSandboxPath() {
    return sandboxPath;
  }

  public void setSandboxPath(String value) {
    sandboxPath = value;
  }

  public String getCallbackPath() {
    return callbackPath;
  }

  public void setCallbackPath(String value) {
    callbackPath = value;
  }

  public String getLiveCheckoutBaseUrl() {
    return liveCheckoutBaseUrl;
  }

  public void setLiveCheckoutBaseUrl(String value) {
    liveCheckoutBaseUrl = value;
  }
}
