package com.ticketwar.backend.traffic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "traffic_block_rules")
public class TrafficBlockRule {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private TrafficBlockTargetType targetType;

  @Column(nullable = false, length = 120)
  private String targetValue;

  @Column(nullable = false, length = 255)
  private String reason;

  @Column(nullable = false)
  private int riskScore;

  @Column(nullable = false)
  private boolean active;

  @Column private OffsetDateTime expiresAt;

  @Column private Long createdBy;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column private Long releasedBy;

  @Column private OffsetDateTime releasedAt;

  @Column(length = 255)
  private String releaseReason;

  protected TrafficBlockRule() {}

  public static TrafficBlockRule create(
      TrafficBlockTargetType targetType,
      String targetValue,
      String reason,
      int riskScore,
      OffsetDateTime expiresAt,
      Long createdBy,
      OffsetDateTime createdAt) {
    TrafficBlockRule rule = new TrafficBlockRule();
    rule.targetType = targetType;
    rule.targetValue = targetValue;
    rule.reason = reason;
    rule.riskScore = Math.max(0, riskScore);
    rule.active = true;
    rule.expiresAt = expiresAt;
    rule.createdBy = createdBy;
    rule.createdAt = createdAt;
    return rule;
  }

  public void release(Long releasedBy, String releaseReason, OffsetDateTime releasedAt) {
    this.active = false;
    this.releasedBy = releasedBy;
    this.releaseReason = normalizeOptional(releaseReason);
    this.releasedAt = releasedAt;
  }

  public boolean isEffectiveAt(OffsetDateTime now) {
    return active && (expiresAt == null || expiresAt.isAfter(now));
  }

  public Long getId() {
    return id;
  }

  public TrafficBlockTargetType getTargetType() {
    return targetType;
  }

  public String getTargetValue() {
    return targetValue;
  }

  public String getReason() {
    return reason;
  }

  public int getRiskScore() {
    return riskScore;
  }

  public boolean isActive() {
    return active;
  }

  public OffsetDateTime getExpiresAt() {
    return expiresAt;
  }

  public Long getCreatedBy() {
    return createdBy;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public Long getReleasedBy() {
    return releasedBy;
  }

  public OffsetDateTime getReleasedAt() {
    return releasedAt;
  }

  public String getReleaseReason() {
    return releaseReason;
  }

  private static String normalizeOptional(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
