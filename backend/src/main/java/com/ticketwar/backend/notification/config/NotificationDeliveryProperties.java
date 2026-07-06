package com.ticketwar.backend.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.notification.delivery")
public class NotificationDeliveryProperties {

  private boolean localProcessingEnabled = true;

  public boolean isLocalProcessingEnabled() {
    return localProcessingEnabled;
  }

  public void setLocalProcessingEnabled(boolean localProcessingEnabled) {
    this.localProcessingEnabled = localProcessingEnabled;
  }
}
