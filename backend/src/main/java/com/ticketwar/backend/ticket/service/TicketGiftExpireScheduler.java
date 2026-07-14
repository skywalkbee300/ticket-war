package com.ticketwar.backend.ticket.service;

import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TicketGiftExpireScheduler {

  private static final Logger log = LoggerFactory.getLogger(TicketGiftExpireScheduler.class);

  private final TicketService ticketService;
  private final MsaRuntimeProperties msaRuntimeProperties;

  public TicketGiftExpireScheduler(
      TicketService ticketService, MsaRuntimeProperties msaRuntimeProperties) {
    this.ticketService = ticketService;
    this.msaRuntimeProperties = msaRuntimeProperties;
  }

  @Scheduled(fixedDelayString = "${app.ticket.gift-expire-scan-ms:60000}")
  public void expireGiftRequests() {
    if (msaRuntimeProperties.isTicketEnabled()) {
      return;
    }
    int expiredCount = ticketService.expireGiftRequests();
    if (expiredCount > 0) {
      log.info("Expired ticket gift requests: count={}", expiredCount);
    }
  }
}
