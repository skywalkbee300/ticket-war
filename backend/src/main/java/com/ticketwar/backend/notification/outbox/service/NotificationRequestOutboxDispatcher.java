package com.ticketwar.backend.notification.outbox.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationRequestOutboxDispatcher {

  private static final Logger log =
      LoggerFactory.getLogger(NotificationRequestOutboxDispatcher.class);

  private final NotificationRequestOutboxItemProcessor itemProcessor;
  private final NotificationRequestOutboxFailureRecorder failureRecorder;

  public NotificationRequestOutboxDispatcher(
      NotificationRequestOutboxItemProcessor itemProcessor,
      NotificationRequestOutboxFailureRecorder failureRecorder) {
    this.itemProcessor = itemProcessor;
    this.failureRecorder = failureRecorder;
  }

  public boolean dispatch(Long outboxId) {
    try {
      return itemProcessor.processOne(outboxId);
    } catch (RuntimeException failure) {
      recordFailureSafely(outboxId, failure);
      log.warn("Notification request dispatch failed: outboxId={}", outboxId, failure);
      return false;
    }
  }

  private void recordFailureSafely(Long outboxId, RuntimeException failure) {
    try {
      failureRecorder.recordFailure(outboxId, failure);
    } catch (RuntimeException recordFailure) {
      log.error(
          "Notification request failure state could not be recorded: outboxId={}",
          outboxId,
          recordFailure);
    }
  }
}
