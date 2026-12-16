package com.ticketwar.backend.membership.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.membership.dto.MembershipPlanListResponseDto;
import com.ticketwar.backend.membership.dto.MembershipSubscriptionResponseDto;
import com.ticketwar.backend.membership.entity.MembershipBenefit;
import com.ticketwar.backend.membership.entity.MembershipPlan;
import com.ticketwar.backend.membership.entity.MembershipSubscription;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import com.ticketwar.backend.membership.repository.MembershipBenefitRepository;
import com.ticketwar.backend.membership.repository.MembershipPlanRepository;
import com.ticketwar.backend.membership.repository.MembershipSubscriptionRepository;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
  private static final OffsetDateTime NOW = OffsetDateTime.now(FIXED_CLOCK);

  @Mock private MembershipPlanRepository membershipPlanRepository;
  @Mock private MembershipBenefitRepository membershipBenefitRepository;
  @Mock private MembershipSubscriptionRepository membershipSubscriptionRepository;
  @Mock private UserRepository userRepository;

  private MembershipService membershipService;

  @BeforeEach
  void setUp() {
    membershipService =
        new MembershipService(
            membershipPlanRepository,
            membershipBenefitRepository,
            membershipSubscriptionRepository,
            userRepository,
            FIXED_CLOCK);
  }

  @Test
  void unscopedPlansCannotBeSubscribedOrReturnedAsHistory() {
    var invalid = org.springframework.beans.BeanUtils.instantiateClass(MembershipPlan.class);
    ReflectionTestUtils.setField(invalid, "code", "PRESALE_BASIC");
    when(userRepository.existsById(10L)).thenReturn(true);
    when(membershipSubscriptionRepository.findActiveByUserId(any(), any(), any()))
        .thenReturn(
            List.of(
                MembershipSubscription.create(10L, invalid, NOW.minusDays(1), NOW.plusDays(1))));
    assertTrue(membershipService.getMyMemberships(10L).memberships().isEmpty());
    when(userRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(user(10L)));
    org.junit.jupiter.api.Assertions.assertThrows(
        com.ticketwar.backend.global.exception.BusinessException.class,
        () -> membershipService.subscribe(10L, "PRESALE_BASIC"));
    verify(membershipPlanRepository, never()).findByCodeAndActiveTrue(any());
  }

  @Test
  void getPlans_shouldMarkSubscribedPlan() {
    Long userId = 10L;
    MembershipPlan plan = plan(1L, "LG_PRESALE_BASIC");
    MembershipBenefit benefit =
        MembershipBenefit.create(plan, BookingAudienceType.PRESALE, null, null, null, true);
    MembershipSubscription subscription =
        MembershipSubscription.create(userId, plan, NOW.minusDays(1), NOW.plusDays(364));
    when(userRepository.existsById(userId)).thenReturn(true);
    when(membershipPlanRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of(plan));
    when(membershipBenefitRepository.findByPlanIdInAndActiveTrueOrderByIdAsc(List.of(1L)))
        .thenReturn(List.of(benefit));
    when(membershipSubscriptionRepository.findActiveByUserId(
            any(), any(), any(MembershipSubscriptionStatus.class)))
        .thenReturn(List.of(subscription));

    MembershipPlanListResponseDto response = membershipService.getPlans(userId);

    assertEquals(1, response.plans().size());
    assertTrue(response.plans().get(0).subscribed());
    assertEquals(List.of(BookingAudienceType.PRESALE), response.plans().get(0).benefits());
  }

  @Test
  void subscribe_shouldCreateSubscriptionWhenNoActiveSubscriptionExists() {
    Long userId = 10L;
    MembershipPlan plan = plan(1L, "LG_SEASON_TICKET_MEMBERSHIP");
    MembershipBenefit benefit =
        MembershipBenefit.create(
            plan, BookingAudienceType.SEASON_TICKET_HOLDER, null, null, null, true);
    when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user(userId)));
    when(membershipPlanRepository.findByCodeAndActiveTrue(plan.getCode()))
        .thenReturn(Optional.of(plan));
    when(membershipSubscriptionRepository.findActiveByUserIdAndPlanCode(
            any(), any(), any(), any(MembershipSubscriptionStatus.class)))
        .thenReturn(Optional.empty());
    when(membershipSubscriptionRepository.save(any(MembershipSubscription.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(membershipBenefitRepository.findByPlanIdInAndActiveTrueOrderByIdAsc(List.of(1L)))
        .thenReturn(List.of(benefit));

    MembershipSubscriptionResponseDto response =
        membershipService.subscribe(userId, plan.getCode());

    assertEquals(plan.getCode(), response.planCode());
    assertEquals(OffsetDateTime.parse("2026-01-01T00:00:00+09:00"), response.startsAt());
    assertEquals(OffsetDateTime.parse("2027-01-01T00:00:00+09:00"), response.endsAt());
    assertEquals(List.of(BookingAudienceType.SEASON_TICKET_HOLDER), response.benefits());
    verify(membershipSubscriptionRepository).save(any(MembershipSubscription.class));
  }

  @Test
  void subscribeRejectsUnpaidMembershipWithPositivePrice() {
    var paid =
        MembershipPlan.createForTeam(
            "LG_PRESALE_BASIC",
            "Paid",
            "Paid",
            10000,
            365,
            true,
            com.ticketwar.backend.membership.entity.MembershipTeam.LG);
    when(userRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(user(10L)));
    when(membershipPlanRepository.findByCodeAndActiveTrue("LG_PRESALE_BASIC"))
        .thenReturn(Optional.of(paid));
    org.junit.jupiter.api.Assertions.assertThrows(
        com.ticketwar.backend.global.exception.BusinessException.class,
        () -> membershipService.subscribe(10L, "LG_PRESALE_BASIC"));
    verify(membershipSubscriptionRepository, never()).save(any());
  }

  @Test
  void subscribeRejectsRetiredPlan() {
    when(userRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(user(10L)));
    org.junit.jupiter.api.Assertions.assertThrows(
        com.ticketwar.backend.global.exception.BusinessException.class,
        () -> membershipService.subscribe(10L, "EARLY_PRESALE_PREMIUM"));
    verify(membershipPlanRepository, never()).findByCodeAndActiveTrue(any());
  }

  @Test
  void subscribe_shouldReturnExistingActiveSubscription() {
    Long userId = 10L;
    MembershipPlan plan = plan(1L, "LG_PRESALE_BASIC");
    MembershipSubscription subscription =
        MembershipSubscription.create(userId, plan, NOW.minusDays(1), NOW.plusDays(364));
    when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user(userId)));
    when(membershipPlanRepository.findByCodeAndActiveTrue(plan.getCode()))
        .thenReturn(Optional.of(plan));
    when(membershipSubscriptionRepository.findActiveByUserIdAndPlanCode(
            any(), any(), any(), any(MembershipSubscriptionStatus.class)))
        .thenReturn(Optional.of(subscription));
    when(membershipBenefitRepository.findByPlanIdInAndActiveTrueOrderByIdAsc(List.of(1L)))
        .thenReturn(List.of());

    MembershipSubscriptionResponseDto response =
        membershipService.subscribe(userId, plan.getCode());

    assertEquals(plan.getCode(), response.planCode());
    verify(membershipSubscriptionRepository, never()).save(any(MembershipSubscription.class));
  }

  @Test
  void getMyMemberships_shouldLoadBenefitsInBatch() {
    Long userId = 10L;
    MembershipPlan presalePlan = plan(1L, "LG_PRESALE_BASIC");
    MembershipPlan earlyPlan = plan(2L, "LG_SEASON_TICKET_MEMBERSHIP");
    MembershipSubscription presaleSubscription =
        MembershipSubscription.create(userId, presalePlan, NOW.minusDays(1), NOW.plusDays(364));
    MembershipSubscription earlySubscription =
        MembershipSubscription.create(userId, earlyPlan, NOW.minusDays(1), NOW.plusDays(364));
    MembershipBenefit presaleBenefit =
        MembershipBenefit.create(presalePlan, BookingAudienceType.PRESALE, null, null, null, true);
    MembershipBenefit earlyBenefit =
        MembershipBenefit.create(
            earlyPlan, BookingAudienceType.SEASON_TICKET_HOLDER, null, null, null, true);
    when(userRepository.existsById(userId)).thenReturn(true);
    when(membershipSubscriptionRepository.findActiveByUserId(
            any(), any(), any(MembershipSubscriptionStatus.class)))
        .thenReturn(List.of(presaleSubscription, earlySubscription));
    when(membershipBenefitRepository.findByPlanIdInAndActiveTrueOrderByIdAsc(List.of(1L, 2L)))
        .thenReturn(List.of(presaleBenefit, earlyBenefit));

    var response = membershipService.getMyMemberships(userId);

    assertEquals(2, response.memberships().size());
    assertEquals(List.of(BookingAudienceType.PRESALE), response.memberships().get(0).benefits());
    assertEquals(
        List.of(BookingAudienceType.SEASON_TICKET_HOLDER),
        response.memberships().get(1).benefits());
    verify(membershipBenefitRepository).findByPlanIdInAndActiveTrueOrderByIdAsc(List.of(1L, 2L));
  }

  private MembershipPlan plan(Long id, String code) {
    MembershipPlan plan =
        MembershipPlan.createForTeam(
            code,
            code,
            code,
            0,
            365,
            true,
            com.ticketwar.backend.membership.entity.MembershipTeam.LG);
    ReflectionTestUtils.setField(plan, "id", id);
    return plan;
  }

  private User user(Long id) {
    User user = new User("user" + id + "@example.com", "password", Role.USER);
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }
}
