package com.ticketwar.backend.realtime.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class SeatEventPublisherTest {

  @Mock private SimpMessagingTemplate messagingTemplate;

  @AfterEach
  void tearDown() {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clearSynchronization();
    }
  }

  @Test
  void publish_shouldSendImmediately_whenNoTransactionSynchronization() {
    SeatEventPublisher publisher = new SeatEventPublisher(messagingTemplate);
    SeatStatusEvent event = sampleEvent(1L, 11L);

    publisher.publish(event);

    verify(messagingTemplate).convertAndSend("/topic/games/1", event);
  }

  @Test
  void publish_shouldSendAfterCommit_whenTransactionSynchronizationActive() {
    SeatEventPublisher publisher = new SeatEventPublisher(messagingTemplate);
    SeatStatusEvent event = sampleEvent(2L, 22L);
    TransactionSynchronizationManager.initSynchronization();

    publisher.publish(event);

    verifyNoInteractions(messagingTemplate);
    List<TransactionSynchronization> synchronizations =
        TransactionSynchronizationManager.getSynchronizations();

    synchronizations.forEach(TransactionSynchronization::afterCommit);

    verify(messagingTemplate).convertAndSend("/topic/games/2", event);
  }

  @Test
  void publish_shouldNotThrow_whenMessagingFails() {
    SeatEventPublisher publisher = new SeatEventPublisher(messagingTemplate);
    SeatStatusEvent event = sampleEvent(3L, 33L);
    doThrow(new RuntimeException("websocket unavailable"))
        .when(messagingTemplate)
        .convertAndSend("/topic/games/3", event);

    assertDoesNotThrow(() -> publisher.publish(event));

    verify(messagingTemplate).convertAndSend("/topic/games/3", event);
  }

  private static SeatStatusEvent sampleEvent(Long gameId, Long seatId) {
    return new SeatStatusEvent(
        SeatEventType.SEAT_HELD,
        "event-" + gameId + "-" + seatId,
        gameId,
        seatId,
        "HELD",
        "HOLDING",
        null,
        100L,
        OffsetDateTime.now().plusMinutes(3),
        OffsetDateTime.now());
  }
}
