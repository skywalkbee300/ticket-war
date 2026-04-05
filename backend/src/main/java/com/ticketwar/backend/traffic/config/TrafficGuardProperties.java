package com.ticketwar.backend.traffic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.traffic")
public class TrafficGuardProperties {

  private boolean enabled = false;
  private String queueTokenHeader = "X-Queue-Token";
  private int queueTokenTtlSeconds = 30;
  private int maxConcurrentPerGame = 300;
  private int rateLimitPerMinuteByIp = 120;
  private int rateLimitPerMinuteByUser = 60;
  private int queueTokenIssueRateLimitPerMinuteByIp = 60;
  private int queueTokenIssueRateLimitPerMinuteByUser = 30;
  private String queueTokenSecret = "change-this-queue-secret";

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getQueueTokenHeader() {
    return queueTokenHeader;
  }

  public void setQueueTokenHeader(String queueTokenHeader) {
    this.queueTokenHeader = queueTokenHeader;
  }

  public int getQueueTokenTtlSeconds() {
    return queueTokenTtlSeconds;
  }

  public void setQueueTokenTtlSeconds(int queueTokenTtlSeconds) {
    this.queueTokenTtlSeconds = queueTokenTtlSeconds;
  }

  public int getMaxConcurrentPerGame() {
    return maxConcurrentPerGame;
  }

  public void setMaxConcurrentPerGame(int maxConcurrentPerGame) {
    this.maxConcurrentPerGame = maxConcurrentPerGame;
  }

  public int getRateLimitPerMinuteByIp() {
    return rateLimitPerMinuteByIp;
  }

  public void setRateLimitPerMinuteByIp(int rateLimitPerMinuteByIp) {
    this.rateLimitPerMinuteByIp = rateLimitPerMinuteByIp;
  }

  public int getRateLimitPerMinuteByUser() {
    return rateLimitPerMinuteByUser;
  }

  public void setRateLimitPerMinuteByUser(int rateLimitPerMinuteByUser) {
    this.rateLimitPerMinuteByUser = rateLimitPerMinuteByUser;
  }

  public int getQueueTokenIssueRateLimitPerMinuteByIp() {
    return queueTokenIssueRateLimitPerMinuteByIp;
  }

  public void setQueueTokenIssueRateLimitPerMinuteByIp(int queueTokenIssueRateLimitPerMinuteByIp) {
    this.queueTokenIssueRateLimitPerMinuteByIp = queueTokenIssueRateLimitPerMinuteByIp;
  }

  public int getQueueTokenIssueRateLimitPerMinuteByUser() {
    return queueTokenIssueRateLimitPerMinuteByUser;
  }

  public void setQueueTokenIssueRateLimitPerMinuteByUser(
      int queueTokenIssueRateLimitPerMinuteByUser) {
    this.queueTokenIssueRateLimitPerMinuteByUser = queueTokenIssueRateLimitPerMinuteByUser;
  }

  public String getQueueTokenSecret() {
    return queueTokenSecret;
  }

  public void setQueueTokenSecret(String queueTokenSecret) {
    this.queueTokenSecret = queueTokenSecret;
  }
}
