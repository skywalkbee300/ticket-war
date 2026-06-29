package com.ticketwar.backend.admin.audit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "admin_audit_logs")
public class AdminAuditLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column private Long actorId;

  @Column(nullable = false, length = 40)
  private String actorRole;

  @Column(nullable = false, length = 80)
  private String action;

  @Column(nullable = false, length = 50)
  private String targetType;

  @Column(nullable = false, length = 120)
  private String targetId;

  @Column(columnDefinition = "TEXT")
  private String reason;

  @Column(length = 80)
  private String traceId;

  @Column(length = 30)
  private String channel;

  @Column(length = 40)
  private String scopeType;

  @Column(length = 120)
  private String scopeId;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  protected AdminAuditLog() {}

  public AdminAuditLog(
      Long actorId,
      String actorRole,
      String action,
      String targetType,
      String targetId,
      String reason,
      String traceId,
      OffsetDateTime createdAt) {
    this(
        actorId,
        actorRole,
        action,
        targetType,
        targetId,
        reason,
        traceId,
        null,
        null,
        null,
        createdAt);
  }

  public AdminAuditLog(
      Long actorId,
      String actorRole,
      String action,
      String targetType,
      String targetId,
      String reason,
      String traceId,
      String channel,
      String scopeType,
      String scopeId,
      OffsetDateTime createdAt) {
    this.actorId = actorId;
    this.actorRole = actorRole;
    this.action = action;
    this.targetType = targetType;
    this.targetId = targetId;
    this.reason = reason;
    this.traceId = traceId;
    this.channel = channel;
    this.scopeType = scopeType;
    this.scopeId = scopeId;
    this.createdAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public Long getActorId() {
    return actorId;
  }

  public String getActorRole() {
    return actorRole;
  }

  public String getAction() {
    return action;
  }

  public String getTargetType() {
    return targetType;
  }

  public String getTargetId() {
    return targetId;
  }

  public String getReason() {
    return reason;
  }

  public String getTraceId() {
    return traceId;
  }

  public String getChannel() {
    return channel;
  }

  public String getScopeType() {
    return scopeType;
  }

  public String getScopeId() {
    return scopeId;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }
}
