package com.ticketwar.paymentservice.saga;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.msa.saga.watchdog")
public class PaymentSagaWatchdogProperties {
  private boolean enabled;
  private long staleAfterSeconds = 300;
  private int batchSize = 100;

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public long getStaleAfterSeconds() {
    return staleAfterSeconds;
  }

  public void setStaleAfterSeconds(long staleAfterSeconds) {
    this.staleAfterSeconds = staleAfterSeconds;
  }

  public int getBatchSize() {
    return batchSize;
  }

  public void setBatchSize(int batchSize) {
    this.batchSize = batchSize;
  }
}
