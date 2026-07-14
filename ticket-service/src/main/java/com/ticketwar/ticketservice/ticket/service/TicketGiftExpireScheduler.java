package com.ticketwar.ticketservice.ticket.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TicketGiftExpireScheduler {

  private final PublicTicketGiftService publicTicketGiftService;

  public TicketGiftExpireScheduler(PublicTicketGiftService publicTicketGiftService) {
    this.publicTicketGiftService = publicTicketGiftService;
  }

  @Scheduled(fixedDelayString = "${app.ticket.gift.expire-scan-ms:60000}")
  public void expireGiftRequests() {
    publicTicketGiftService.expireGiftRequests();
  }
}
