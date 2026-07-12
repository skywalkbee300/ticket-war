package com.ticketwar.backend.payment.event.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentDomainEventOutboxDispatcher {

  private static final Logger log =
      LoggerFactory.getLogger(PaymentDomainEventOutboxDispatcher.class);

  private final PaymentDomainEventOutboxItemProcessor itemProcessor;
  private final PaymentDomainEventOutboxFailureRecorder failureRecorder;

  public PaymentDomainEventOutboxDispatcher(
      PaymentDomainEventOutboxItemProcessor itemProcessor,
      PaymentDomainEventOutboxFailureRecorder failureRecorder) {
    this.itemProcessor = itemProcessor;
    this.failureRecorder = failureRecorder;
  }

  public boolean dispatch(Long outboxId) {
    try {
      return itemProcessor.processOne(outboxId);
    } catch (RuntimeException failure) {
      recordFailureSafely(outboxId, failure);
      log.warn("Payment domain event dispatch failed: outboxId={}", outboxId, failure);
      return false;
    }
  }

  private void recordFailureSafely(Long outboxId, RuntimeException failure) {
    try {
      failureRecorder.recordFailure(outboxId, failure);
    } catch (RuntimeException recordFailure) {
      log.error(
          "Payment domain event failure state could not be recorded: outboxId={}",
          outboxId,
          recordFailure);
    }
  }
}
