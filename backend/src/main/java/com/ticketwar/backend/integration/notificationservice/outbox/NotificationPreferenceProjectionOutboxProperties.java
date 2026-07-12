package com.ticketwar.backend.integration.notificationservice.outbox;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.notification.preference-outbox")
public class NotificationPreferenceProjectionOutboxProperties {

  private int batchSize = 100;
  private int maxRetryCount = 10;
  private long retryDelaySeconds = 30;
  private long processingTimeoutSeconds = 120;

  public int getBatchSize() {
    return batchSize;
  }

  public void setBatchSize(int batchSize) {
    this.batchSize = Math.max(1, batchSize);
  }

  public int getMaxRetryCount() {
    return maxRetryCount;
  }

  public void setMaxRetryCount(int maxRetryCount) {
    this.maxRetryCount = Math.max(1, maxRetryCount);
  }

  public long getRetryDelaySeconds() {
    return retryDelaySeconds;
  }

  public void setRetryDelaySeconds(long retryDelaySeconds) {
    this.retryDelaySeconds = Math.max(1, retryDelaySeconds);
  }

  public long getProcessingTimeoutSeconds() {
    return processingTimeoutSeconds;
  }

  public void setProcessingTimeoutSeconds(long processingTimeoutSeconds) {
    this.processingTimeoutSeconds = Math.max(1, processingTimeoutSeconds);
  }
}
