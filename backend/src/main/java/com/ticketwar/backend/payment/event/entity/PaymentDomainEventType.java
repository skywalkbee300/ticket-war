package com.ticketwar.backend.payment.event.entity;

public enum PaymentDomainEventType {
  PAYMENT_SUCCEEDED("payment.succeeded.v1", 1),
  PAYMENT_FAILED("payment.failed.v1", 1),
  PAYMENT_REFUND_COMPLETED("payment.refund.completed.v1", 1);

  private final String eventType;
  private final int version;

  PaymentDomainEventType(String eventType, int version) {
    this.eventType = eventType;
    this.version = version;
  }

  public String eventType() {
    return eventType;
  }

  public int version() {
    return version;
  }

  public static PaymentDomainEventType fromEventType(String eventType) {
    for (PaymentDomainEventType type : values()) {
      if (type.eventType.equals(eventType)) {
        return type;
      }
    }
    throw new IllegalArgumentException("Unsupported payment event type: " + eventType);
  }
}
