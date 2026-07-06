package com.ticketwar.backend.global.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.internal-service.http")
public class InternalServiceHttpClientProperties {

  private Duration connectTimeout = Duration.ofSeconds(2);
  private Duration readTimeout = Duration.ofSeconds(5);

  public Duration getConnectTimeout() {
    return connectTimeout;
  }

  public void setConnectTimeout(Duration connectTimeout) {
    if (connectTimeout != null && !connectTimeout.isNegative() && !connectTimeout.isZero()) {
      this.connectTimeout = connectTimeout;
    }
  }

  public Duration getReadTimeout() {
    return readTimeout;
  }

  public void setReadTimeout(Duration readTimeout) {
    if (readTimeout != null && !readTimeout.isNegative() && !readTimeout.isZero()) {
      this.readTimeout = readTimeout;
    }
  }
}
