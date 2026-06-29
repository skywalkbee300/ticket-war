package com.ticketwar.backend.pricing.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.membership.service.MembershipEligibilityService;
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
  @Mock private MembershipEligibilityService membershipEligibilityService;

  private BookingAccessGrantService bookingAccessGrantService;

  @BeforeEach
  void setUp() {
    bookingAccessGrantService =
        new BookingAccessGrantService(bookingAccessGrantRepository, membershipEligibilityService);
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
    when(membershipEligibilityService.resolveAudienceType(userId, game, now))
        .thenReturn(BookingAudienceType.GENERAL);
    when(membershipEligibilityService.pickHigherPriority(
            BookingAudienceType.GENERAL, BookingAudienceType.SEASON_TICKET_HOLDER))
        .thenReturn(BookingAudienceType.SEASON_TICKET_HOLDER);
    when(membershipEligibilityService.pickHigherPriority(
            BookingAudienceType.SEASON_TICKET_HOLDER, BookingAudienceType.GENERAL))
        .thenReturn(BookingAudienceType.SEASON_TICKET_HOLDER);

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
    when(membershipEligibilityService.resolveAudienceType(userId, game, now))
        .thenReturn(BookingAudienceType.GENERAL);
    when(membershipEligibilityService.pickHigherPriority(
            BookingAudienceType.GENERAL, BookingAudienceType.GENERAL))
        .thenReturn(BookingAudienceType.GENERAL);

    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.GENERAL, audienceType);
    assertFalse(bookingAccessGrantService.hasPriorityAccess(userId, game, now));
  }

  @Test
  void resolveAudienceType_shouldUseMembershipBenefitWhenManualGrantMissing() {
    Long userId = 10L;
    Game game = game(1L);
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    when(bookingAccessGrantRepository.findByUserIdAndActiveTrue(userId)).thenReturn(List.of());
    when(membershipEligibilityService.resolveAudienceType(userId, game, now))
        .thenReturn(BookingAudienceType.PRESALE);
    when(membershipEligibilityService.pickHigherPriority(
            BookingAudienceType.GENERAL, BookingAudienceType.PRESALE))
        .thenReturn(BookingAudienceType.PRESALE);

    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.PRESALE, audienceType);
  }

  @Test
  void resolveAudienceType_shouldPickHigherPriorityBetweenManualAndMembership() {
    Long userId = 10L;
    Game game = game(1L);
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    BookingAccessGrant grant =
        BookingAccessGrant.create(
            userId,
            game.getId(),
            BookingAudienceType.PRESALE,
            now.minusHours(1),
            now.plusHours(1),
            true);
    when(bookingAccessGrantRepository.findByUserIdAndActiveTrue(userId)).thenReturn(List.of(grant));
    when(membershipEligibilityService.resolveAudienceType(userId, game, now))
        .thenReturn(BookingAudienceType.EARLY_PRESALE);
    when(membershipEligibilityService.pickHigherPriority(
            BookingAudienceType.GENERAL, BookingAudienceType.PRESALE))
        .thenReturn(BookingAudienceType.PRESALE);
    when(membershipEligibilityService.pickHigherPriority(
            BookingAudienceType.PRESALE, BookingAudienceType.EARLY_PRESALE))
        .thenReturn(BookingAudienceType.EARLY_PRESALE);

    BookingAudienceType audienceType =
        bookingAccessGrantService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.EARLY_PRESALE, audienceType);
  }
}
