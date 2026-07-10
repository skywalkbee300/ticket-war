package com.ticketwar.backend.msa.event.consumer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.OffsetDateTime;

@Entity
@Table(
    name = "domain_event_consumer_inbox",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_domain_event_consumer_inbox_event_consumer",
            columnNames = {"event_id", "consumer_name"}))
public class DomainEventConsumerInbox {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120)
  private String eventId;

  @Column(nullable = false, length = 120)
  private String eventType;

  @Column(nullable = false)
  private Integer eventVersion;

  @Column(length = 220)
  private String dedupeKey;

  @Column(nullable = false, length = 120)
  private String consumerName;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private DomainEventConsumerInboxStatus status;

  @Column(length = 500)
  private String lastError;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  @Column private OffsetDateTime processedAt;

  protected DomainEventConsumerInbox() {}

  public DomainEventConsumerInbox(
      String eventId,
      String eventType,
      Integer eventVersion,
      String dedupeKey,
      String consumerName,
      OffsetDateTime createdAt) {
    this.eventId = eventId;
    this.eventType = eventType;
    this.eventVersion = eventVersion;
    this.dedupeKey = dedupeKey;
    this.consumerName = consumerName;
    this.status = DomainEventConsumerInboxStatus.PROCESSING;
    this.createdAt = createdAt;
    this.updatedAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public String getEventId() {
    return eventId;
  }

  public String getConsumerName() {
    return consumerName;
  }

  public String getEventType() {
    return eventType;
  }

  public Integer getEventVersion() {
    return eventVersion;
  }

  public String getDedupeKey() {
    return dedupeKey;
  }

  public DomainEventConsumerInboxStatus getStatus() {
    return status;
  }

  public String getLastError() {
    return lastError;
  }

  public OffsetDateTime getProcessedAt() {
    return processedAt;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }

  public boolean isProcessed() {
    return status == DomainEventConsumerInboxStatus.PROCESSED;
  }

  public void markProcessing(OffsetDateTime now) {
    this.status = DomainEventConsumerInboxStatus.PROCESSING;
    this.lastError = null;
    this.updatedAt = now;
  }

  public void markProcessed(OffsetDateTime now) {
    this.status = DomainEventConsumerInboxStatus.PROCESSED;
    this.lastError = null;
    this.processedAt = now;
    this.updatedAt = now;
  }

  public void markFailed(String failureMessage, OffsetDateTime now) {
    this.status = DomainEventConsumerInboxStatus.FAILED;
    this.lastError = truncate(failureMessage);
    this.updatedAt = now;
  }

  private String truncate(String failureMessage) {
    if (failureMessage == null || failureMessage.isBlank()) {
      return "Domain event consumer failed.";
    }
    String normalized = failureMessage.trim();
    return normalized.length() <= 500 ? normalized : normalized.substring(0, 500);
  }
}
