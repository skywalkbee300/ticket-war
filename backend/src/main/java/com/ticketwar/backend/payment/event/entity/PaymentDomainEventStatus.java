package com.ticketwar.backend.payment.event.entity;

public enum PaymentDomainEventStatus {
  PENDING,
  PROCESSING,
  PROCESSED,
  FAILED,
  DEAD_LETTER
}
