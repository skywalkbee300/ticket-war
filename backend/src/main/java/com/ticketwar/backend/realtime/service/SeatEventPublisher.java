package com.ticketwar.backend.realtime.service;

import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class SeatEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(SeatEventPublisher.class);

    private final SimpMessagingTemplate messagingTemplate;

    public SeatEventPublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void publish(SeatStatusEvent event) {
        String destination = "/topic/games/" + event.gameId();
        messagingTemplate.convertAndSend(destination, event);
        log.debug("Seat event published: destination={}, eventType={}, seatId={}", destination, event.eventType(), event.seatId());
    }
}
