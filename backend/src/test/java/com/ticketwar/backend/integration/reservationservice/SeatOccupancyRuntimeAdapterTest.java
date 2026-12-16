package com.ticketwar.backend.integration.reservationservice;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ticketwar.backend.game.service.SeatOccupancyPort;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import org.junit.jupiter.api.Test;

class SeatOccupancyRuntimeAdapterTest {
  private final MsaRuntimeProperties p = new MsaRuntimeProperties();
  private final ExternalReservationServiceClient client =
      mock(ExternalReservationServiceClient.class);
  private final SeatOccupancyRuntimeAdapter adapter = new SeatOccupancyRuntimeAdapter(p, client);

  @Test
  void monolithDoesNotCallRemoteService() {
    assertThat(adapter.find(1L, 2L)).isEmpty();
    verifyNoInteractions(client);
  }

  @Test
  void msaReadsRemoteOccupancy() {
    p.setReservationEnabled(true);
    when(client.getSeatOccupancy(1L, 2L))
        .thenReturn(
            new SeatOccupancyPort.Occupancy[] {
              new SeatOccupancyPort.Occupancy(3L, "HELD", true, 4L, null)
            });
    assertThat(adapter.find(1L, 2L).orElseThrow().get(3L).heldByMe()).isTrue();
  }

  @Test
  void outageDoesNotFallBackToLegacyState() {
    p.setReservationEnabled(true);
    when(client.getSeatOccupancy(1L, 2L))
        .thenThrow(new org.springframework.web.client.ResourceAccessException("down"));
    assertThatThrownBy(() -> adapter.find(1L, 2L)).isInstanceOf(BusinessException.class);
  }
}
