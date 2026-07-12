package com.ticketwar.backend.notification.outbox.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationRequestOutboxDispatcherTest {

  @Mock private NotificationRequestOutboxItemProcessor itemProcessor;
  @Mock private NotificationRequestOutboxFailureRecorder failureRecorder;

  private NotificationRequestOutboxDispatcher dispatcher;

  @BeforeEach
  void setUp() {
    dispatcher = new NotificationRequestOutboxDispatcher(itemProcessor, failureRecorder);
  }

  @Test
  void dispatch_shouldReturnProcessorResult() {
    when(itemProcessor.processOne(10L)).thenReturn(true);

    assertTrue(dispatcher.dispatch(10L));
  }

  @Test
  void dispatch_shouldRecordFailureWithoutPropagatingIt() {
    IllegalStateException failure = new IllegalStateException("mail provider down");
    doThrow(failure).when(itemProcessor).processOne(10L);

    assertFalse(dispatcher.dispatch(10L));
    verify(failureRecorder).recordFailure(10L, failure);
  }

  @Test
  void dispatch_shouldNotPropagateFailureRecorderError() {
    IllegalStateException failure = new IllegalStateException("mail provider down");
    doThrow(failure).when(itemProcessor).processOne(10L);
    doThrow(new IllegalStateException("database down"))
        .when(failureRecorder)
        .recordFailure(10L, failure);

    assertFalse(dispatcher.dispatch(10L));
  }
}
