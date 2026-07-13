package com.ticketwar.paymentservice.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.payment.public-api")
public class PaymentPublicApiProperties {
  private boolean sandboxActionsEnabled;

  public boolean isSandboxActionsEnabled() {
    return sandboxActionsEnabled;
  }

  public void setSandboxActionsEnabled(boolean sandboxActionsEnabled) {
    this.sandboxActionsEnabled = sandboxActionsEnabled;
  }
}
