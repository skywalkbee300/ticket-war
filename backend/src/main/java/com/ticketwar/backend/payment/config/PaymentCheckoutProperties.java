package com.ticketwar.backend.payment.config;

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

  public void setTtlSeconds(long ttlSeconds) {
    this.ttlSeconds = ttlSeconds;
  }

  public String getTokenSecret() {
    return tokenSecret;
  }

  public void setTokenSecret(String tokenSecret) {
    this.tokenSecret = tokenSecret;
  }

  public String getProvider() {
    return provider;
  }

  public void setProvider(String provider) {
    this.provider = provider;
  }

  public String getFrontendBaseUrl() {
    return frontendBaseUrl;
  }

  public void setFrontendBaseUrl(String frontendBaseUrl) {
    this.frontendBaseUrl = frontendBaseUrl;
  }

  public String getSandboxPath() {
    return sandboxPath;
  }

  public void setSandboxPath(String sandboxPath) {
    this.sandboxPath = sandboxPath;
  }

  public String getCallbackPath() {
    return callbackPath;
  }

  public void setCallbackPath(String callbackPath) {
    this.callbackPath = callbackPath;
  }

  public String getLiveCheckoutBaseUrl() {
    return liveCheckoutBaseUrl;
  }

  public void setLiveCheckoutBaseUrl(String liveCheckoutBaseUrl) {
    this.liveCheckoutBaseUrl = liveCheckoutBaseUrl;
  }
}
