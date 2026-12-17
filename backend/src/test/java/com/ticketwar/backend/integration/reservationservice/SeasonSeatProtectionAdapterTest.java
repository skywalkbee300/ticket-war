package com.ticketwar.backend.integration.reservationservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.client.ResourceAccessException;

class SeasonSeatProtectionAdapterTest {
  private final ExternalReservationServiceClient client =
      mock(ExternalReservationServiceClient.class);
  private final SeasonSeatProtectionAdapter adapter = new SeasonSeatProtectionAdapter(client);

  @Test
  void emptySelectionDoesNotCallReservationService() {
    assertThat(adapter.syncAndFindOwners(List.of())).isEmpty();
    verifyNoInteractions(client);
  }

  @Test
  void sendsBatchesWithLocalSeasonAndCombinesOwners() {
    Seat first = seat(101L);
    Seat last = seat(102L);
    var seats = new java.util.ArrayList<>(Collections.nCopies(500, first));
    seats.add(last);
    when(client.syncSeasonCatalog(any()))
        .thenReturn(new SeasonSeatContract.Owner[] {new SeasonSeatContract.Owner(101L, 10L)})
        .thenReturn(new SeasonSeatContract.Owner[] {new SeasonSeatContract.Owner(102L, 20L)});

    assertThat(adapter.syncAndFindOwners(seats)).isEqualTo(Map.of(101L, 10L, 102L, 20L));

    var calls = ArgumentCaptor.forClass(SeasonSeatContract.Catalog.class);
    verify(client, times(2)).syncSeasonCatalog(calls.capture());
    assertThat(calls.getAllValues().getFirst().seats()).hasSize(500);
    assertThat(calls.getAllValues().getLast().seats()).hasSize(1);
    var identity = calls.getAllValues().getLast().seats().getFirst();
    assertThat(identity.seatId()).isEqualTo(102L);
    assertThat(identity.gameId()).isEqualTo(1L);
    assertThat(identity.seasonYear()).isEqualTo(2027);
    assertThat(identity.status()).isEqualTo("AVAILABLE");
  }

  @Test
  void missingResponseDoesNotTreatSeatsAsUnowned() {
    when(client.syncSeasonCatalog(any())).thenReturn(null);

    assertUnavailable(seat(101L));
  }

  @Test
  void reservationServiceOutageDoesNotTreatSeatsAsUnowned() {
    when(client.syncSeasonCatalog(any())).thenThrow(new ResourceAccessException("unavailable"));

    assertUnavailable(seat(101L));
  }

  private void assertUnavailable(Seat seat) {
    assertThatThrownBy(() -> adapter.syncAndFindOwners(List.of(seat)))
        .isInstanceOfSatisfying(
            BusinessException.class,
            error ->
                assertThat(error.getErrorCode())
                    .isEqualTo(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE));
  }

  private Seat seat(long id) {
    Seat seat = mock(Seat.class);
    Game game = mock(Game.class);
    when(seat.getId()).thenReturn(id);
    when(seat.getGame()).thenReturn(game);
    when(seat.getSection()).thenReturn("101");
    when(seat.getRowLabel()).thenReturn("A");
    when(seat.getSeatNumber()).thenReturn(1);
    when(seat.getPrice()).thenReturn(16000);
    when(seat.getStatus()).thenReturn(SeatStatus.AVAILABLE);
    when(game.getId()).thenReturn(1L);
    when(game.getHomeTeam()).thenReturn("LG");
    when(game.getAwayTeam()).thenReturn("Doosan");
    when(game.getStadiumName()).thenReturn("Jamsil");
    when(game.getStartsAt()).thenReturn(OffsetDateTime.parse("2026-12-31T16:00:00Z"));
    when(game.getStatus()).thenReturn(GameStatus.SCHEDULED);
    return seat;
  }
}
