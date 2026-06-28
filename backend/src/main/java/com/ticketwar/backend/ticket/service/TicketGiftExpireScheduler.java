package com.ticketwar.backend.ticket.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TicketGiftExpireScheduler {

  private static final Logger log = LoggerFactory.getLogger(TicketGiftExpireScheduler.class);

  private final TicketService ticketService;

  public TicketGiftExpireScheduler(TicketService ticketService) {
    this.ticketService = ticketService;
  }

  @Scheduled(fixedDelayString = "${app.ticket.gift-expire-scan-ms:60000}")
  public void expireGiftRequests() {
    int expiredCount = ticketService.expireGiftRequests();
    if (expiredCount > 0) {
      log.info("Expired ticket gift requests: count={}", expiredCount);
    }
  }
}
