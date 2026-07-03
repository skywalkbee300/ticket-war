package com.ticketwar.backend.traffic.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.traffic")
public class TrafficGuardProperties {

  private boolean enabled = false;

  @NotBlank private String queueTokenHeader = "X-Queue-Token";

  @Positive private int queueTokenTtlSeconds = 600;

  @Positive private int maxConcurrentPerGame = 300;

  @Positive private int rateLimitPerMinuteByIp = 120;

  @Positive private int rateLimitPerMinuteByUser = 60;

  @Positive private int queueTokenIssueRateLimitPerMinuteByIp = 60;

  @Positive private int queueTokenIssueRateLimitPerMinuteByUser = 30;
  private boolean botProtectionEnabled = true;
  private List<String> blockedUserAgentKeywords =
      List.of(
          "curl",
          "wget",
          "python-requests",
          "postmanruntime",
          "insomnia",
          "headless",
          "selenium",
          "playwright",
          "puppeteer",
          "scrapy",
          "aiohttp");
  private boolean captchaEnabled = false;

  @NotBlank private String captchaTokenHeader = "X-Captcha-Token";

  @NotBlank private String captchaVerifyUrl = "https://hcaptcha.com/siteverify";

  @NotBlank private String captchaSecret = "change-this-captcha-secret";

  @NotBlank private String queueTokenSecret = "change-this-queue-secret";

  private boolean riskDetectionEnabled = true;

  private boolean riskBasedCaptchaEnabled = true;

  @Positive private int captchaRiskScoreThreshold = 60;

  @Positive private int autoBlockRiskScoreThreshold = 100;

  @Positive private int riskCooldownSeconds = 300;

  @Positive private int suspiciousQueueTokenRequestsPerMinuteByIp = 20;

  @Positive private int suspiciousSeatHoldRequestsPerMinuteByUser = 30;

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

  public boolean isBotProtectionEnabled() {
    return botProtectionEnabled;
  }

  public void setBotProtectionEnabled(boolean botProtectionEnabled) {
    this.botProtectionEnabled = botProtectionEnabled;
  }

  public List<String> getBlockedUserAgentKeywords() {
    return blockedUserAgentKeywords;
  }

  public void setBlockedUserAgentKeywords(List<String> blockedUserAgentKeywords) {
    this.blockedUserAgentKeywords = blockedUserAgentKeywords;
  }

  public boolean isCaptchaEnabled() {
    return captchaEnabled;
  }

  public void setCaptchaEnabled(boolean captchaEnabled) {
    this.captchaEnabled = captchaEnabled;
  }

  public String getCaptchaTokenHeader() {
    return captchaTokenHeader;
  }

  public void setCaptchaTokenHeader(String captchaTokenHeader) {
    this.captchaTokenHeader = captchaTokenHeader;
  }

  public String getCaptchaVerifyUrl() {
    return captchaVerifyUrl;
  }

  public void setCaptchaVerifyUrl(String captchaVerifyUrl) {
    this.captchaVerifyUrl = captchaVerifyUrl;
  }

  public String getCaptchaSecret() {
    return captchaSecret;
  }

  public void setCaptchaSecret(String captchaSecret) {
    this.captchaSecret = captchaSecret;
  }

  public boolean isRiskDetectionEnabled() {
    return riskDetectionEnabled;
  }

  public void setRiskDetectionEnabled(boolean riskDetectionEnabled) {
    this.riskDetectionEnabled = riskDetectionEnabled;
  }

  public boolean isRiskBasedCaptchaEnabled() {
    return riskBasedCaptchaEnabled;
  }

  public void setRiskBasedCaptchaEnabled(boolean riskBasedCaptchaEnabled) {
    this.riskBasedCaptchaEnabled = riskBasedCaptchaEnabled;
  }

  public int getCaptchaRiskScoreThreshold() {
    return captchaRiskScoreThreshold;
  }

  public void setCaptchaRiskScoreThreshold(int captchaRiskScoreThreshold) {
    this.captchaRiskScoreThreshold = captchaRiskScoreThreshold;
  }

  public int getAutoBlockRiskScoreThreshold() {
    return autoBlockRiskScoreThreshold;
  }

  public void setAutoBlockRiskScoreThreshold(int autoBlockRiskScoreThreshold) {
    this.autoBlockRiskScoreThreshold = autoBlockRiskScoreThreshold;
  }

  public int getRiskCooldownSeconds() {
    return riskCooldownSeconds;
  }

  public void setRiskCooldownSeconds(int riskCooldownSeconds) {
    this.riskCooldownSeconds = riskCooldownSeconds;
  }

  public int getSuspiciousQueueTokenRequestsPerMinuteByIp() {
    return suspiciousQueueTokenRequestsPerMinuteByIp;
  }

  public void setSuspiciousQueueTokenRequestsPerMinuteByIp(
      int suspiciousQueueTokenRequestsPerMinuteByIp) {
    this.suspiciousQueueTokenRequestsPerMinuteByIp = suspiciousQueueTokenRequestsPerMinuteByIp;
  }

  public int getSuspiciousSeatHoldRequestsPerMinuteByUser() {
    return suspiciousSeatHoldRequestsPerMinuteByUser;
  }

  public void setSuspiciousSeatHoldRequestsPerMinuteByUser(
      int suspiciousSeatHoldRequestsPerMinuteByUser) {
    this.suspiciousSeatHoldRequestsPerMinuteByUser = suspiciousSeatHoldRequestsPerMinuteByUser;
  }

  @AssertTrue(message = "queue-token-secret must be configured when traffic guard is enabled")
  public boolean isQueueTokenSecretConfiguredWhenEnabled() {
    return !enabled || isConfigured(queueTokenSecret);
  }

  @AssertTrue(message = "captcha-secret must be configured when captcha is enabled")
  public boolean isCaptchaSecretConfiguredWhenEnabled() {
    return !captchaEnabled || isConfigured(captchaSecret);
  }

  @AssertTrue(
      message =
          "blocked-user-agent-keywords must contain at least one keyword when bot protection is enabled")
  public boolean isBlockedUserAgentKeywordsConfiguredWhenEnabled() {
    return !botProtectionEnabled
        || (blockedUserAgentKeywords != null && !blockedUserAgentKeywords.isEmpty());
  }

  private boolean isConfigured(String value) {
    return value != null && !value.isBlank() && !value.startsWith("change-this");
  }
}
