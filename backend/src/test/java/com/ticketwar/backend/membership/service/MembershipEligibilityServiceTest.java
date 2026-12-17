package com.ticketwar.backend.membership.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.membership.entity.MembershipBenefit;
import com.ticketwar.backend.membership.entity.MembershipPlan;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import com.ticketwar.backend.membership.repository.MembershipBenefitRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MembershipEligibilityServiceTest {

  @Mock private MembershipBenefitRepository membershipBenefitRepository;

  private MembershipEligibilityService membershipEligibilityService;

  @BeforeEach
  void setUp() {
    membershipEligibilityService = new MembershipEligibilityService(membershipBenefitRepository);
  }

  @Test
  void resolveAudienceType_shouldReturnHighestActiveMembershipBenefit() {
    Long userId = 10L;
    Game game = game(1L);
    org.springframework.test.util.ReflectionTestUtils.setField(game, "homeTeam", "LG 트윈스");
    org.springframework.test.util.ReflectionTestUtils.setField(
        game, "startsAt", OffsetDateTime.parse("2026-06-15T18:30:00+09:00"));
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    MembershipPlan plan =
        MembershipPlan.createForTeam(
            "LG_SEASON_TICKET_MEMBERSHIP",
            "시즌권",
            "시즌권",
            0,
            365,
            true,
            com.ticketwar.backend.membership.entity.MembershipTeam.LG);
    MembershipBenefit presale =
        MembershipBenefit.create(plan, BookingAudienceType.PRESALE, null, null, null, true);
    MembershipBenefit earlyPresale =
        MembershipBenefit.create(
            plan, BookingAudienceType.SEASON_TICKET_HOLDER, null, null, null, true);
    when(membershipBenefitRepository.findActiveBenefitsByUserId(
            userId, now, MembershipSubscriptionStatus.ACTIVE))
        .thenReturn(List.of(presale, earlyPresale));

    BookingAudienceType audienceType =
        membershipEligibilityService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.SEASON_TICKET_HOLDER, audienceType);
  }

  @Test
  void resolveAudienceType_shouldIgnoreBenefitForOtherGame() {
    Long userId = 10L;
    Game game = game(1L);
    org.springframework.test.util.ReflectionTestUtils.setField(game, "homeTeam", "LG 트윈스");
    org.springframework.test.util.ReflectionTestUtils.setField(
        game, "startsAt", OffsetDateTime.parse("2026-06-15T18:30:00+09:00"));
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    MembershipPlan plan =
        MembershipPlan.createForTeam(
            "LG_PRESALE_BASIC",
            "선예매",
            "선예매",
            0,
            365,
            true,
            com.ticketwar.backend.membership.entity.MembershipTeam.LG);
    MembershipBenefit otherGameBenefit =
        MembershipBenefit.create(plan, BookingAudienceType.PRESALE, 99L, null, null, true);
    when(membershipBenefitRepository.findActiveBenefitsByUserId(
            userId, now, MembershipSubscriptionStatus.ACTIVE))
        .thenReturn(List.of(otherGameBenefit));

    BookingAudienceType audienceType =
        membershipEligibilityService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.GENERAL, audienceType);
  }

  @Test
  void clubMembershipAppliesOnlyToHomeGamesAndLegacyDoesNotGrantAccess() {
    var now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    var game = Game.create("LG 트윈스", "두산 베어스", now.plusDays(1), "잠실 야구장");
    var plan =
        MembershipPlan.createForTeam(
            "LG_PRESALE_BASIC",
            "LG 선예매",
            "",
            0,
            365,
            true,
            com.ticketwar.backend.membership.entity.MembershipTeam.LG);
    var benefit =
        MembershipBenefit.create(plan, BookingAudienceType.PRESALE, null, null, null, true);
    when(membershipBenefitRepository.findActiveBenefitsByUserId(
            10L, now, MembershipSubscriptionStatus.ACTIVE))
        .thenReturn(List.of(benefit));
    assertEquals(
        BookingAudienceType.PRESALE,
        membershipEligibilityService.resolveAudienceType(10L, game, now));
    var away = Game.create("두산 베어스", "LG 트윈스", now.plusDays(1), "잠실 야구장");
    assertEquals(
        BookingAudienceType.GENERAL,
        membershipEligibilityService.resolveAudienceType(10L, away, now));
    // Simulate an invalid stale record defensively; production cannot create this plan.
    var legacy = org.springframework.beans.BeanUtils.instantiateClass(MembershipPlan.class);
    org.springframework.test.util.ReflectionTestUtils.setField(legacy, "code", "PRESALE_BASIC");
    when(membershipBenefitRepository.findActiveBenefitsByUserId(
            10L, now, MembershipSubscriptionStatus.ACTIVE))
        .thenReturn(
            List.of(
                MembershipBenefit.create(
                    legacy, BookingAudienceType.PRESALE, null, null, null, true)));
    assertEquals(
        BookingAudienceType.GENERAL,
        membershipEligibilityService.resolveAudienceType(10L, game, now));
  }

  @Test
  void currentMembershipDoesNotApplyToNextSeasonGame() {
    Game game = game(1L);
    org.springframework.test.util.ReflectionTestUtils.setField(game, "homeTeam", "LG 트윈스");
    org.springframework.test.util.ReflectionTestUtils.setField(
        game, "startsAt", OffsetDateTime.parse("2027-01-02T18:30:00+09:00"));
    assertEquals(
        BookingAudienceType.GENERAL,
        membershipEligibilityService.resolveAudienceType(
            10L, game, OffsetDateTime.parse("2026-12-25T10:00:00+09:00")));
    org.mockito.Mockito.verifyNoInteractions(membershipBenefitRepository);
  }
}
