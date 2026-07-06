package com.ticketwar.backend.payment.event.entity;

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
@Table(name = "payment_domain_event_outbox")
public class PaymentDomainEventOutbox {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 80, unique = true)
  private String eventId;

  @Column(nullable = false, length = 100)
  private String eventType;

  @Column(nullable = false)
  private Integer eventVersion;

  @Column(nullable = false, length = 120)
  private String paymentRequestId;

  @Column(nullable = false, length = 220, unique = true)
  private String dedupeKey;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payloadJson;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private PaymentDomainEventStatus status;

  @Column(nullable = false)
  private Integer attemptCount;

  @Column private OffsetDateTime nextRetryAt;

  @Column(length = 500)
  private String lastError;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  @Column private OffsetDateTime processedAt;

  protected PaymentDomainEventOutbox() {}

  public PaymentDomainEventOutbox(
      String eventId,
      String eventType,
      Integer eventVersion,
      String paymentRequestId,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt) {
    this.eventId = eventId;
    this.eventType = eventType;
    this.eventVersion = eventVersion;
    this.paymentRequestId = paymentRequestId;
    this.dedupeKey = dedupeKey;
    this.payloadJson = payloadJson;
    this.status = PaymentDomainEventStatus.PENDING;
    this.attemptCount = 0;
    this.nextRetryAt = createdAt;
    this.createdAt = createdAt;
    this.updatedAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public String getEventId() {
    return eventId;
  }

  public String getEventType() {
    return eventType;
  }

  public Integer getEventVersion() {
    return eventVersion;
  }

  public String getPaymentRequestId() {
    return paymentRequestId;
  }

  public String getDedupeKey() {
    return dedupeKey;
  }

  public String getPayloadJson() {
    return payloadJson;
  }

  public PaymentDomainEventStatus getStatus() {
    return status;
  }

  public Integer getAttemptCount() {
    return attemptCount;
  }

  public OffsetDateTime getNextRetryAt() {
    return nextRetryAt;
  }

  public String getLastError() {
    return lastError;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }

  public OffsetDateTime getProcessedAt() {
    return processedAt;
  }

  public boolean isProcessable(OffsetDateTime now) {
    return (status == PaymentDomainEventStatus.PENDING || status == PaymentDomainEventStatus.FAILED)
        && (nextRetryAt == null || !nextRetryAt.isAfter(now));
  }

  public void markProcessing(OffsetDateTime now) {
    this.status = PaymentDomainEventStatus.PROCESSING;
    this.updatedAt = now;
  }

  public void markProcessed(OffsetDateTime now) {
    this.status = PaymentDomainEventStatus.PROCESSED;
    this.processedAt = now;
    this.nextRetryAt = null;
    this.lastError = null;
    this.updatedAt = now;
  }

  public void markFailed(
      String failureMessage, OffsetDateTime failedAt, int maxRetryCount, long retryDelaySeconds) {
    this.attemptCount = currentAttemptCount() + 1;
    this.lastError = truncateFailureMessage(failureMessage);
    this.updatedAt = failedAt;
    if (this.attemptCount >= Math.max(1, maxRetryCount)) {
      this.status = PaymentDomainEventStatus.DEAD_LETTER;
      this.nextRetryAt = null;
      return;
    }
    this.status = PaymentDomainEventStatus.FAILED;
    this.nextRetryAt = failedAt.plusSeconds(Math.max(1, retryDelaySeconds));
  }

  private int currentAttemptCount() {
    return attemptCount == null ? 0 : attemptCount;
  }

  private String truncateFailureMessage(String failureMessage) {
    if (failureMessage == null || failureMessage.isBlank()) {
      return "Payment domain event processing failed.";
    }
    String normalized = failureMessage.trim();
    if (normalized.length() <= 500) {
      return normalized;
    }
    return normalized.substring(0, 500);
  }
}
