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
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    MembershipPlan plan = MembershipPlan.create("PREMIUM", "프리미엄", "선선예매", 0, 365, true);
    MembershipBenefit presale =
        MembershipBenefit.create(plan, BookingAudienceType.PRESALE, null, null, null, true);
    MembershipBenefit earlyPresale =
        MembershipBenefit.create(plan, BookingAudienceType.EARLY_PRESALE, null, null, null, true);
    when(membershipBenefitRepository.findActiveBenefitsByUserId(
            userId, now, MembershipSubscriptionStatus.ACTIVE))
        .thenReturn(List.of(presale, earlyPresale));

    BookingAudienceType audienceType =
        membershipEligibilityService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.EARLY_PRESALE, audienceType);
  }

  @Test
  void resolveAudienceType_shouldIgnoreBenefitForOtherGame() {
    Long userId = 10L;
    Game game = game(1L);
    OffsetDateTime now = OffsetDateTime.parse("2026-06-10T10:00:00+09:00");
    MembershipPlan plan = MembershipPlan.create("PRESALE", "선예매", "선예매", 0, 365, true);
    MembershipBenefit otherGameBenefit =
        MembershipBenefit.create(plan, BookingAudienceType.PRESALE, 99L, null, null, true);
    when(membershipBenefitRepository.findActiveBenefitsByUserId(
            userId, now, MembershipSubscriptionStatus.ACTIVE))
        .thenReturn(List.of(otherGameBenefit));

    BookingAudienceType audienceType =
        membershipEligibilityService.resolveAudienceType(userId, game, now);

    assertEquals(BookingAudienceType.GENERAL, audienceType);
  }
}
