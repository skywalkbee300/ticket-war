package com.ticketwar.backend.msa.event.consumer;

public enum DomainEventConsumerInboxStatus {
  PROCESSING,
  PROCESSED,
  FAILED
}
