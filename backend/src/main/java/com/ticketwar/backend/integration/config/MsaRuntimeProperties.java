package com.ticketwar.backend.integration.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.msa")
public class MsaRuntimeProperties {

  private boolean paymentEnabled = false;
  private boolean reservationEnabled = false;
  private boolean ticketEnabled = false;

  public boolean isPaymentEnabled() {
    return paymentEnabled;
  }

  public void setPaymentEnabled(boolean paymentEnabled) {
    this.paymentEnabled = paymentEnabled;
  }

  public boolean isReservationEnabled() {
    return reservationEnabled;
  }

  public void setReservationEnabled(boolean reservationEnabled) {
    this.reservationEnabled = reservationEnabled;
  }

  public boolean isTicketEnabled() {
    return ticketEnabled;
  }

  public void setTicketEnabled(boolean ticketEnabled) {
    this.ticketEnabled = ticketEnabled;
  }
}
