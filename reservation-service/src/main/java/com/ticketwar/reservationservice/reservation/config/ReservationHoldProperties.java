package com.ticketwar.reservationservice.reservation.config;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "app.reservation.hold")
public class ReservationHoldProperties {

  @Positive private long seconds = 480;
  @Positive private int maxPerUser = 2;

  public long getSeconds() {
    return seconds;
  }

  public void setSeconds(long seconds) {
    this.seconds = seconds;
  }

  public int getMaxPerUser() {
    return maxPerUser;
  }

  public void setMaxPerUser(int maxPerUser) {
    this.maxPerUser = maxPerUser;
  }
}
