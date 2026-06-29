package com.ticketwar.backend.pricing.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.pricing.entity.BookingAccessGrant;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BookingAccessGrantServiceTest {

  @Mock private BookingAccessGrantRepository bookingAccessGrantRepository;

  private BookingAccessGrantService bookingAccessGrantService;

  @BeforeEach
  void setUp() {
    bookingAccessGrantService = new BookingAccessGrantService(bookingAccessGrantRepository);
  }

  @Test
  void resolveAudienceType_shouldReturnActiveGrantForGame() {
    Long userId = 10L;
    Game game = game(1L);
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    BookingAccessGrant grant =
        BookingAccessGrant.create(
            userId,
            game.getId(),
            BookingAudienceType.SEASON_TICKET_HOLDER,
            now.minusHours(1),
            now.plusHours(1),
            true);
    when(bookingAccessGrantRepository.findByUserIdAndActiveTrue(userId)).thenReturn(List.of(grant));

    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.SEASON_TICKET_HOLDER, audienceType);
    assertTrue(bookingAccessGrantService.hasPriorityAccess(userId, game, now));
  }

  @Test
  void resolveAudienceType_shouldReturnGeneralWhenGrantExpired() {
    Long userId = 10L;
    Game game = game(1L);
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    BookingAccessGrant grant =
        BookingAccessGrant.create(
            userId,
            game.getId(),
            BookingAudienceType.PRESALE,
            now.minusHours(3),
            now.minusHours(1),
            true);
    when(bookingAccessGrantRepository.findByUserIdAndActiveTrue(userId)).thenReturn(List.of(grant));

    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.GENERAL, audienceType);
    assertFalse(bookingAccessGrantService.hasPriorityAccess(userId, game, now));
  }
}
