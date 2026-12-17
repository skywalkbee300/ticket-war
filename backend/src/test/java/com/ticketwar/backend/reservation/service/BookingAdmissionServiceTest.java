package com.ticketwar.backend.reservation.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.pricing.service.BookingAccessGrantService;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BookingAdmissionServiceTest {
  private void validateAt(String time, BookingAudienceType audience) {
    var games = mock(GameRepository.class);
    var policies = mock(ReservationPolicyService.class);
    var grants = mock(BookingAccessGrantService.class);
    var game = Game.create("두산", "LG", OffsetDateTime.parse("2026-10-21T18:30:00+09:00"), "잠실");
    when(games.findById(1L)).thenReturn(Optional.of(game));
    when(policies.resolveForGame(game)).thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));
    when(grants.resolveAudienceType(eq(7L), eq(game), any())).thenReturn(audience);
    new BookingAdmissionService(
            games,
            policies,
            grants,
            Clock.fixed(OffsetDateTime.parse(time).toInstant(), ZoneOffset.UTC))
        .validate(7L, 1L);
  }

  @Test
  void presaleRequiresBothMembershipAndTenOClock() {
    assertThrows(
        BusinessException.class,
        () -> validateAt("2026-10-14T09:59:59+09:00", BookingAudienceType.PRESALE));
    assertDoesNotThrow(() -> validateAt("2026-10-14T10:00:00+09:00", BookingAudienceType.PRESALE));
    assertThrows(
        BusinessException.class,
        () -> validateAt("2026-10-14T10:59:59+09:00", BookingAudienceType.GENERAL));
    assertDoesNotThrow(() -> validateAt("2026-10-14T11:00:00+09:00", BookingAudienceType.GENERAL));
  }

  @Test
  void originalCloseBoundaryIsStillEnforced() {
    assertThrows(
        BusinessException.class,
        () -> validateAt("2026-10-21T18:20:00+09:00", BookingAudienceType.PRESALE));
  }
}
