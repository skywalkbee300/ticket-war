package com.ticketwar.backend.reservation.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Validated
@Component
@ConfigurationProperties(prefix = "app.reservation")
public class ReservationProperties {

  @Positive private long holdSeconds = 180;

  @Positive private int maxHoldPerUser = 2;

  @Positive private int maxTicketsPerUserPerGame = 2;

  @PositiveOrZero private long openMinutesBeforeGame = 10080;

  @PositiveOrZero private long closeMinutesBeforeGame = 10;

  @PositiveOrZero private long cancellationDeadlineMinutesBeforeGame = 30;

  @Positive private int expireBatchSize = 200;

  @Positive private long checkoutGraceSeconds = 300;

  @Positive private long batchHoldLockSeconds = 5;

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

  @AssertTrue(
      message =
          "open-minutes-before-game must be greater than or equal to close-minutes-before-game")
  public boolean isReservationWindowValid() {
    return openMinutesBeforeGame >= closeMinutesBeforeGame;
  }

  @AssertTrue(
      message =
          "cancellation-deadline-minutes-before-game must be greater than or equal to close-minutes-before-game")
  public boolean isCancellationWindowValid() {
    return cancellationDeadlineMinutesBeforeGame >= closeMinutesBeforeGame;
  }
}
