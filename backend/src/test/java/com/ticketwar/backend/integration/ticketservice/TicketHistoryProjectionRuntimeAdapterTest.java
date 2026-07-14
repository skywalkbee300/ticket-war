package com.ticketwar.backend.integration.ticketservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

class TicketHistoryProjectionRuntimeAdapterTest {

  private MsaRuntimeProperties properties;
  private TicketRepository ticketRepository;
  private ExternalTicketServiceClient externalTicketServiceClient;
  private TicketHistoryProjectionRuntimeAdapter adapter;

  @BeforeEach
  void setUp() {
    properties = new MsaRuntimeProperties();
    ticketRepository = mock(TicketRepository.class);
    externalTicketServiceClient = mock(ExternalTicketServiceClient.class);
    adapter =
        new TicketHistoryProjectionRuntimeAdapter(
            properties, ticketRepository, externalTicketServiceClient);
  }

  @Test
  void findByReservationIds_shouldUseExternalProjectionWhenTicketCutoverEnabled() {
    properties.setTicketEnabled(true);
    when(externalTicketServiceClient.getTicketsByReservationIds(List.of(10L)))
        .thenReturn(
            new ExternalTicketHistoryProjectionList(
                List.of(
                    new ExternalTicketHistoryProjection(10L, "TW-1", "ISSUED", null, null, null))));

    var result = adapter.findByReservationIds(List.of(10L));

    assertThat(result)
        .singleElement()
        .satisfies(
            ticket -> {
              assertThat(ticket.reservationId()).isEqualTo(10L);
              assertThat(ticket.ticketNumber()).isEqualTo("TW-1");
            });
    verify(ticketRepository, never()).findHistoryByReservationIds(List.of(10L));
  }

  @Test
  void findByReservationIds_shouldFailClosedWhenTicketServiceUnavailable() {
    properties.setTicketEnabled(true);
    when(externalTicketServiceClient.getTicketsByReservationIds(List.of(10L)))
        .thenThrow(new RestClientException("unavailable"));

    assertThatThrownBy(() -> adapter.findByReservationIds(List.of(10L)))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(503));
  }
}
