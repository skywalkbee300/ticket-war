package com.ticketwar.backend.membership.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.*;
import com.ticketwar.backend.game.service.SeasonSeatProtectionPort;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.reservationservice.*;
import com.ticketwar.backend.membership.dto.*;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import com.ticketwar.backend.support.DomainFixtures;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SeasonSeatMembershipServiceTest {
  private final MembershipService memberships = mock(MembershipService.class);
  private final GameRepository games = mock(GameRepository.class);
  private final SeatRepository seats = mock(SeatRepository.class);
  private final SeasonSeatProtectionPort protection = mock(SeasonSeatProtectionPort.class);
  private final ExternalReservationServiceClient client =
      mock(ExternalReservationServiceClient.class);
  private final MsaRuntimeProperties runtime = new MsaRuntimeProperties();
  private SeasonSeatMembershipService service;
  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-06-01T00:00:00Z");

  @BeforeEach
  void setup() {
    runtime.setReservationEnabled(true);
    service =
        new SeasonSeatMembershipService(
            memberships,
            games,
            seats,
            protection,
            client,
            runtime,
            Clock.fixed(NOW.toInstant(), ZoneOffset.UTC),
            mock(jakarta.persistence.EntityManager.class));
  }

  private void member() {
    when(memberships.getMyMemberships(10L))
        .thenReturn(
            new MyMembershipListResponseDto(
                List.of(
                    new MembershipSubscriptionResponseDto(
                        20L,
                        "LG_SEASON_TICKET_MEMBERSHIP",
                        "LG 시즌권",
                        NOW.minusDays(1),
                        NOW.plusMonths(6),
                        MembershipSubscriptionStatus.ACTIVE,
                        List.of(),
                        "LG",
                        "LG 트윈스",
                        2026))));
  }

  @Test
  void requiresAnActiveMatchingSeasonTicket() {
    when(memberships.getMyMemberships(10L)).thenReturn(new MyMembershipListResponseDto(List.of()));
    assertThatThrownBy(() -> service.assign(10L, "LG_SEASON_TICKET_MEMBERSHIP", 101L))
        .hasMessageContaining("시즌권 가입");
    verifyNoInteractions(client, seats, games, protection);
  }

  @Test
  void rejectsAwayGamesBeforeCallingAllocation() {
    member();
    var away = Game.create("두산 베어스", "LG 트윈스", NOW.plusDays(1), "잠실 야구장");
    var seat = DomainFixtures.seat(101L, away, SeatStatus.AVAILABLE);
    when(seats.findById(101L)).thenReturn(Optional.of(seat));
    when(games.findAllByOrderByStartsAtAsc()).thenReturn(List.of(away));
    assertThatThrownBy(() -> service.assign(10L, "LG_SEASON_TICKET_MEMBERSHIP", 101L))
        .hasMessageContaining("홈경기 좌석");
    verifyNoInteractions(client, protection);
  }

  @Test
  void forwardsVerifiedIdentityAndWholeSeasonCatalog() {
    member();
    var game = Game.create("LG 트윈스", "두산 베어스", NOW.plusDays(1), "잠실 야구장");
    ReflectionTestUtils.setField(game, "id", 1L);
    var seat = DomainFixtures.seat(101L, game, SeatStatus.AVAILABLE);
    when(seats.findById(101L)).thenReturn(Optional.of(seat));
    when(games.findAllByOrderByStartsAtAsc()).thenReturn(List.of(game));
    when(seats.lockSeasonSeatTargets(List.of(1L), "잠실 야구장", "A", "1", 1)).thenReturn(List.of(seat));
    when(client.seasonSeat(20L, 10L)).thenReturn(new SeasonSeatContract.Assignment(null));
    when(client.assignSeasonSeat(any()))
        .thenAnswer(i -> new SeasonSeatContract.Assignment(i.getArgument(0)));
    var result = service.assign(10L, "LG_SEASON_TICKET_MEMBERSHIP", 101L);
    assertThat(result.fixedSeat().subscriptionId()).isEqualTo(20L);
    assertThat(result.fixedSeat().userId()).isEqualTo(10L);
    assertThat(result.fixedSeat().homeTeam()).isEqualTo("LG 트윈스");
    verify(protection).syncAndFindOwners(List.of(seat));
  }
}
