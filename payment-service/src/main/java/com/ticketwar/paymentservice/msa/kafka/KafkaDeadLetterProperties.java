package com.ticketwar.paymentservice.msa.kafka;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.msa.kafka.dead-letter")
public class KafkaDeadLetterProperties {
  private boolean enabled;
  private String topicSuffix = ".dead-letter.v1";
  private long retryBackoffMs = 1000;
  private long maxRetries = 2;

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getTopicSuffix() {
    return topicSuffix;
  }

  public void setTopicSuffix(String topicSuffix) {
    if (topicSuffix != null && !topicSuffix.isBlank()) {
      this.topicSuffix = topicSuffix.trim();
    }
  }

  public long getRetryBackoffMs() {
    return retryBackoffMs;
  }

  public void setRetryBackoffMs(long retryBackoffMs) {
    this.retryBackoffMs = Math.max(0, retryBackoffMs);
  }

  public long getMaxRetries() {
    return maxRetries;
  }

  public void setMaxRetries(long maxRetries) {
    this.maxRetries = Math.max(0, maxRetries);
  }
}
