package com.ticketwar.backend.resale.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Validated
@Component
@ConfigurationProperties(prefix = "app.resale")
public class ResaleProperties {

  @Positive private long offerTtlSeconds = 7200;

  @Positive private long offerExpireScanMs = 60000;

  @Positive private int offerExpireBatchSize = 100;

  @Positive private int acceptedOfferPaymentRetryLimit = 1;

  public long getOfferTtlSeconds() {
    return offerTtlSeconds;
  }

  public void setOfferTtlSeconds(long offerTtlSeconds) {
    this.offerTtlSeconds = offerTtlSeconds;
  }

  public long getOfferExpireScanMs() {
    return offerExpireScanMs;
  }

  public void setOfferExpireScanMs(long offerExpireScanMs) {
    this.offerExpireScanMs = offerExpireScanMs;
  }

  public int getOfferExpireBatchSize() {
    return offerExpireBatchSize;
  }

  public void setOfferExpireBatchSize(int offerExpireBatchSize) {
    this.offerExpireBatchSize = offerExpireBatchSize;
  }

  public int getAcceptedOfferPaymentRetryLimit() {
    return acceptedOfferPaymentRetryLimit;
  }

  public void setAcceptedOfferPaymentRetryLimit(int acceptedOfferPaymentRetryLimit) {
    this.acceptedOfferPaymentRetryLimit = acceptedOfferPaymentRetryLimit;
  }
}
