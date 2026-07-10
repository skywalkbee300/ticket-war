package com.ticketwar.reservationservice.msa.kafka;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.msa.kafka.relay")
public class KafkaEventRelayProperties {

  private boolean enabled;
  private String topic;
  private int batchSize = 100;
  private int maxRetryCount = 5;
  private long retryDelaySeconds = 60;
  private long processingTimeoutSeconds = 300;

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getTopic() {
    return topic;
  }

  public void setTopic(String topic) {
    this.topic = topic;
  }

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
