package com.ticketwar.backend.payment.event.service;

import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import java.util.List;
import java.util.stream.Collectors;

public class PaymentDomainEventSagaException extends RuntimeException {

  private final String eventId;
  private final String eventType;
  private final List<String> failedConsumers;

  public PaymentDomainEventSagaException(
      PaymentDomainEventPayload payload, List<String> failedConsumers, RuntimeException cause) {
    super(toMessage(payload, failedConsumers), cause);
    this.eventId = payload == null ? null : payload.eventId();
    this.eventType = payload == null ? null : payload.eventType();
    this.failedConsumers = List.copyOf(failedConsumers);
  }

  public String getEventId() {
    return eventId;
  }

  public String getEventType() {
    return eventType;
  }

  public List<String> getFailedConsumers() {
    return failedConsumers;
  }

  private static String toMessage(PaymentDomainEventPayload payload, List<String> failedConsumers) {
    String eventType = payload == null ? "unknown" : payload.eventType();
    String failedConsumerText = failedConsumers.stream().sorted().collect(Collectors.joining(", "));
    return "Payment domain event saga failed: eventType="
        + eventType
        + ", failedConsumers="
        + failedConsumerText;
  }
}
