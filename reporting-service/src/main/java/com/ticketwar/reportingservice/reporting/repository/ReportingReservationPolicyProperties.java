package com.ticketwar.reportingservice.reporting.repository;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "app.reporting.reservation-policy")
public class ReportingReservationPolicyProperties {

  private long openMinutesBeforeGame = 10080;
  private long closeMinutesBeforeGame = 30;

  public long getOpenMinutesBeforeGame() {
    return openMinutesBeforeGame;
  }

  public void setOpenMinutesBeforeGame(long openMinutesBeforeGame) {
    this.openMinutesBeforeGame = openMinutesBeforeGame;
  }

  public long getCloseMinutesBeforeGame() {
    return closeMinutesBeforeGame;
  }

  public void setCloseMinutesBeforeGame(long closeMinutesBeforeGame) {
    this.closeMinutesBeforeGame = closeMinutesBeforeGame;
  }
}
