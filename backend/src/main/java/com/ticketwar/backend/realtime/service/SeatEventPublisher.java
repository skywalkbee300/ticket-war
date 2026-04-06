package com.ticketwar.backend.realtime.service;

import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class SeatEventPublisher {

  private static final Logger log = LoggerFactory.getLogger(SeatEventPublisher.class);

  private final SimpMessagingTemplate messagingTemplate;

  public SeatEventPublisher(SimpMessagingTemplate messagingTemplate) {
    this.messagingTemplate = messagingTemplate;
  }

  public void publish(SeatStatusEvent event) {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              doPublish(event);
            }
          });
      return;
    }
    doPublish(event);
  }

  private void doPublish(SeatStatusEvent event) {
    String destination = "/topic/games/" + event.gameId();
    try {
      messagingTemplate.convertAndSend(destination, event);
      log.debug(
          "Seat event published: destination={}, eventType={}, seatId={}",
          destination,
          event.eventType(),
          event.seatId());
    } catch (RuntimeException exception) {
      log.error(
          "Seat event publish failed: destination={}, eventType={}, seatId={}, message={}",
          destination,
          event.eventType(),
          event.seatId(),
          exception.getMessage(),
          exception);
    }
  }
}
