package com.ticketwar.backend.integration.reportingservice.outbox;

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
@Table(name = "reporting_projection_outbox")
public class ReportingProjectionOutbox {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ReportingProjectionType projectionType;

  @Column(nullable = false, length = 180)
  private String aggregateKey;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payloadJson;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ReportingProjectionOutboxStatus status;

  @Column(nullable = false)
  private int attemptCount;

  private OffsetDateTime nextRetryAt;

  @Column(length = 500)
  private String lastError;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  private OffsetDateTime processedAt;

  protected ReportingProjectionOutbox() {}

  public ReportingProjectionOutbox(
      ReportingProjectionType projectionType,
      String aggregateKey,
      String payloadJson,
      OffsetDateTime createdAt) {
    this.projectionType = projectionType;
    this.aggregateKey = aggregateKey;
    this.payloadJson = payloadJson;
    this.status = ReportingProjectionOutboxStatus.PENDING;
    this.nextRetryAt = createdAt;
    this.createdAt = createdAt;
    this.updatedAt = createdAt;
  }

  public boolean isProcessable(OffsetDateTime now) {
    return (status == ReportingProjectionOutboxStatus.PENDING
            || status == ReportingProjectionOutboxStatus.FAILED)
        && (nextRetryAt == null || !nextRetryAt.isAfter(now));
  }

  public void markProcessing(OffsetDateTime now) {
    status = ReportingProjectionOutboxStatus.PROCESSING;
    updatedAt = now;
  }

  public void markProcessed(OffsetDateTime now) {
    status = ReportingProjectionOutboxStatus.PROCESSED;
    processedAt = now;
    nextRetryAt = null;
    lastError = null;
    updatedAt = now;
  }

  public void markFailed(
      String failureMessage, OffsetDateTime now, int maxRetryCount, long retryDelaySeconds) {
    attemptCount++;
    lastError = truncate(failureMessage);
    updatedAt = now;
    if (attemptCount >= Math.max(1, maxRetryCount)) {
      status = ReportingProjectionOutboxStatus.DEAD_LETTER;
      nextRetryAt = null;
      return;
    }
    status = ReportingProjectionOutboxStatus.FAILED;
    nextRetryAt = now.plusSeconds(Math.max(1, retryDelaySeconds));
  }

  public boolean isProcessing() {
    return status == ReportingProjectionOutboxStatus.PROCESSING;
  }

  public Long getId() {
    return id;
  }

  public ReportingProjectionType getProjectionType() {
    return projectionType;
  }

  public String getAggregateKey() {
    return aggregateKey;
  }

  public String getPayloadJson() {
    return payloadJson;
  }

  public ReportingProjectionOutboxStatus getStatus() {
    return status;
  }

  public int getAttemptCount() {
    return attemptCount;
  }

  public OffsetDateTime getNextRetryAt() {
    return nextRetryAt;
  }

  public String getLastError() {
    return lastError;
  }

  private String truncate(String value) {
    if (value == null || value.isBlank()) {
      return "Reporting projection delivery failed.";
    }
    String normalized = value.trim();
    return normalized.length() <= 500 ? normalized : normalized.substring(0, 500);
  }
}
