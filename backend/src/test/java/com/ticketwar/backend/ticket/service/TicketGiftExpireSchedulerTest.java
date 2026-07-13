package com.ticketwar.backend.ticket.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import org.junit.jupiter.api.Test;

class TicketGiftExpireSchedulerTest {

  @Test
  void expireGiftRequests_shouldSkipLegacyStoreWhenTicketCutoverEnabled() {
    TicketService ticketService = mock(TicketService.class);
    MsaRuntimeProperties properties = new MsaRuntimeProperties();
    properties.setTicketEnabled(true);
    TicketGiftExpireScheduler scheduler = new TicketGiftExpireScheduler(ticketService, properties);

    scheduler.expireGiftRequests();

    verify(ticketService, never()).expireGiftRequests();
  }

  @Test
  void expireGiftRequests_shouldUseLegacyStoreWhenTicketCutoverDisabled() {
    TicketService ticketService = mock(TicketService.class);
    MsaRuntimeProperties properties = new MsaRuntimeProperties();
    TicketGiftExpireScheduler scheduler = new TicketGiftExpireScheduler(ticketService, properties);

    scheduler.expireGiftRequests();

    verify(ticketService).expireGiftRequests();
  }
}
