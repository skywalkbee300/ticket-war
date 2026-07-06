package com.ticketwar.notificationservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.notification.request-outbox")
public class NotificationRequestOutboxProperties {

  private int batchSize = 100;
  private int maxRetryCount = 5;
  private long retryDelaySeconds = 60;
  private long processingTimeoutSeconds = 300;

  public int getBatchSize() {
    return batchSize;
  }

  public void setBatchSize(int batchSize) {
    this.batchSize = batchSize;
  }

  public int getMaxRetryCount() {
    return maxRetryCount;
  }

  public void setMaxRetryCount(int maxRetryCount) {
    this.maxRetryCount = maxRetryCount;
  }

  public long getRetryDelaySeconds() {
    return retryDelaySeconds;
  }

  public void setRetryDelaySeconds(long retryDelaySeconds) {
    this.retryDelaySeconds = retryDelaySeconds;
  }

  public long getProcessingTimeoutSeconds() {
    return processingTimeoutSeconds;
  }

  public void setProcessingTimeoutSeconds(long processingTimeoutSeconds) {
    this.processingTimeoutSeconds = processingTimeoutSeconds;
  }
}
