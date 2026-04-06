package com.ticketwar.backend.reservation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.reservation")
public class ReservationProperties {

  private long holdSeconds = 180;
  private int maxHoldPerUser = 2;
  private int maxTicketsPerUserPerGame = 2;
  private long openMinutesBeforeGame = 10080;
  private long closeMinutesBeforeGame = 10;
  private long cancellationDeadlineMinutesBeforeGame = 30;
  private int expireBatchSize = 200;
  private long checkoutGraceSeconds = 300;
  private long batchHoldLockSeconds = 5;

  public long getHoldSeconds() {
    return holdSeconds;
  }

  public void setHoldSeconds(long holdSeconds) {
    this.holdSeconds = holdSeconds;
  }

  public int getMaxHoldPerUser() {
    return maxHoldPerUser;
  }

  public void setMaxHoldPerUser(int maxHoldPerUser) {
    this.maxHoldPerUser = maxHoldPerUser;
  }

  public int getMaxTicketsPerUserPerGame() {
    return maxTicketsPerUserPerGame;
  }

  public void setMaxTicketsPerUserPerGame(int maxTicketsPerUserPerGame) {
    this.maxTicketsPerUserPerGame = maxTicketsPerUserPerGame;
  }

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

  public long getCancellationDeadlineMinutesBeforeGame() {
    return cancellationDeadlineMinutesBeforeGame;
  }

  public void setCancellationDeadlineMinutesBeforeGame(long cancellationDeadlineMinutesBeforeGame) {
    this.cancellationDeadlineMinutesBeforeGame = cancellationDeadlineMinutesBeforeGame;
  }

  public int getExpireBatchSize() {
    return expireBatchSize;
  }

  public void setExpireBatchSize(int expireBatchSize) {
    this.expireBatchSize = expireBatchSize;
  }

  public long getCheckoutGraceSeconds() {
    return checkoutGraceSeconds;
  }

  public void setCheckoutGraceSeconds(long checkoutGraceSeconds) {
    this.checkoutGraceSeconds = checkoutGraceSeconds;
  }

  public long getBatchHoldLockSeconds() {
    return batchHoldLockSeconds;
  }

  public void setBatchHoldLockSeconds(long batchHoldLockSeconds) {
    this.batchHoldLockSeconds = batchHoldLockSeconds;
  }
}
