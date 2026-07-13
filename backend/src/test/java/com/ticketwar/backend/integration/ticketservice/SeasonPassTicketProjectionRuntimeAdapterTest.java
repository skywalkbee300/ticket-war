package com.ticketwar.backend.integration.ticketservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeasonPassTicketProjectionRuntimeAdapterTest {

  private MsaRuntimeProperties properties;
  private TicketRepository ticketRepository;
  private ExternalTicketServiceClient externalTicketServiceClient;
  private SeasonPassTicketProjectionRuntimeAdapter adapter;

  @BeforeEach
  void setUp() {
    properties = new MsaRuntimeProperties();
    ticketRepository = mock(TicketRepository.class);
    externalTicketServiceClient = mock(ExternalTicketServiceClient.class);
    adapter =
        new SeasonPassTicketProjectionRuntimeAdapter(
            properties, ticketRepository, externalTicketServiceClient);
  }

  @Test
  void findByOwnerUserId_shouldUseExternalProjectionAndFilterSeasonTickets() {
    properties.setTicketEnabled(true);
    when(externalTicketServiceClient.getTicketsByOwner(30L))
        .thenReturn(
            new ExternalTicketOwnerProjectionList(
                List.of(ticket("SEASON_TICKET"), ticket("ONLINE"))));

    var result = adapter.findByOwnerUserId(30L);

    assertThat(result)
        .singleElement()
        .satisfies(ticket -> assertThat(ticket.ticketNumber()).isEqualTo("TW-SEASON_TICKET"));
    verify(ticketRepository, never()).findSeasonPassTicketsByUserId(30L);
  }

  private ExternalTicketOwnerProjection ticket(String bookingChannel) {
    return new ExternalTicketOwnerProjection(
        "TW-" + bookingChannel,
        40L,
        "가상 야구장",
        "홈팀",
        "원정팀",
        OffsetDateTime.parse("2026-07-20T18:30:00+09:00"),
        "SCHEDULED",
        50L,
        "1루 스카이존",
        "A",
        1,
        bookingChannel,
        "MOBILE_QR",
        "ISSUED",
        null);
  }
}
