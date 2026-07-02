package com.ticketwar.backend.membership.service;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.membership.dto.MembershipPlanListResponseDto;
import com.ticketwar.backend.membership.dto.MembershipPlanResponseDto;
import com.ticketwar.backend.membership.dto.MembershipSubscriptionResponseDto;
import com.ticketwar.backend.membership.dto.MyMembershipListResponseDto;
import com.ticketwar.backend.membership.entity.MembershipBenefit;
import com.ticketwar.backend.membership.entity.MembershipPlan;
import com.ticketwar.backend.membership.entity.MembershipSubscription;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import com.ticketwar.backend.membership.repository.MembershipBenefitRepository;
import com.ticketwar.backend.membership.repository.MembershipPlanRepository;
import com.ticketwar.backend.membership.repository.MembershipSubscriptionRepository;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MembershipService {

  private final MembershipPlanRepository membershipPlanRepository;
  private final MembershipBenefitRepository membershipBenefitRepository;
  private final MembershipSubscriptionRepository membershipSubscriptionRepository;
  private final UserRepository userRepository;
  private final Clock clock;

  public MembershipService(
      MembershipPlanRepository membershipPlanRepository,
      MembershipBenefitRepository membershipBenefitRepository,
      MembershipSubscriptionRepository membershipSubscriptionRepository,
      UserRepository userRepository,
      Clock clock) {
    this.membershipPlanRepository = membershipPlanRepository;
    this.membershipBenefitRepository = membershipBenefitRepository;
    this.membershipSubscriptionRepository = membershipSubscriptionRepository;
    this.userRepository = userRepository;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public MembershipPlanListResponseDto getPlans(Long userId) {
    validateUser(userId);
    OffsetDateTime now = now();
    List<MembershipPlan> plans = membershipPlanRepository.findByActiveTrueOrderByIdAsc();
    Map<Long, List<MembershipBenefit>> benefitsByPlanId = findBenefitsByPlanId(plans);
    Map<String, MembershipSubscription> activeSubscriptionsByPlanCode =
        membershipSubscriptionRepository
            .findActiveByUserId(userId, now, MembershipSubscriptionStatus.ACTIVE)
            .stream()
            .collect(
                Collectors.toMap(
                    subscription -> subscription.getPlan().getCode(),
                    Function.identity(),
                    (left, right) -> left));

    return new MembershipPlanListResponseDto(
        plans.stream()
            .map(
                plan ->
                    toPlanResponse(
                        plan,
                        benefitsByPlanId.getOrDefault(plan.getId(), List.of()),
                        activeSubscriptionsByPlanCode.get(plan.getCode())))
            .toList());
  }

  @Transactional(readOnly = true)
  public MyMembershipListResponseDto getMyMemberships(Long userId) {
    validateUser(userId);
    OffsetDateTime now = now();
    List<MembershipSubscription> subscriptions =
        membershipSubscriptionRepository.findActiveByUserId(
            userId, now, MembershipSubscriptionStatus.ACTIVE);
    Map<Long, List<MembershipBenefit>> benefitsByPlanId =
        findBenefitsByPlanId(subscriptions.stream().map(MembershipSubscription::getPlan).toList());

    return new MyMembershipListResponseDto(
        subscriptions.stream()
            .map(
                subscription ->
                    toSubscriptionResponse(
                        subscription,
                        benefitsByPlanId.getOrDefault(subscription.getPlan().getId(), List.of())))
            .toList());
  }

  @Transactional
  public MembershipSubscriptionResponseDto subscribe(Long userId, String planCode) {
    lockUserForSubscription(userId);
    OffsetDateTime now = now();
    MembershipPlan plan =
        membershipPlanRepository
            .findByCodeAndActiveTrue(planCode)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));

    return membershipSubscriptionRepository
        .findActiveByUserIdAndPlanCode(
            userId, plan.getCode(), now, MembershipSubscriptionStatus.ACTIVE)
        .map(this::toSubscriptionResponse)
        .orElseGet(
            () -> {
              MembershipSubscription subscription =
                  MembershipSubscription.create(
                      userId, plan, now, now.plusDays(plan.getDurationDays()));
              return toSubscriptionResponse(membershipSubscriptionRepository.save(subscription));
            });
  }

  private void validateUser(Long userId) {
    if (userId == null || !userRepository.existsById(userId)) {
      throw new BusinessException(CommonErrorCode.NOT_FOUND);
    }
  }

  private void lockUserForSubscription(Long userId) {
    if (userId == null || userRepository.findByIdForUpdate(userId).isEmpty()) {
      throw new BusinessException(CommonErrorCode.NOT_FOUND);
    }
  }

  private Map<Long, List<MembershipBenefit>> findBenefitsByPlanId(List<MembershipPlan> plans) {
    List<Long> planIds =
        plans.stream().map(MembershipPlan::getId).filter(id -> id != null).toList();
    if (planIds.isEmpty()) {
      return Map.of();
    }
    return membershipBenefitRepository.findByPlanIdInAndActiveTrueOrderByIdAsc(planIds).stream()
        .collect(Collectors.groupingBy(benefit -> benefit.getPlan().getId()));
  }

  private MembershipPlanResponseDto toPlanResponse(
      MembershipPlan plan,
      List<MembershipBenefit> benefits,
      MembershipSubscription activeSubscription) {
    return new MembershipPlanResponseDto(
        plan.getId(),
        plan.getCode(),
        plan.getName(),
        plan.getDescription(),
        plan.getPrice(),
        plan.getDurationDays(),
        plan.getActive(),
        toAudienceTypes(benefits),
        activeSubscription != null,
        activeSubscription == null ? null : activeSubscription.getEndsAt());
  }

  private MembershipSubscriptionResponseDto toSubscriptionResponse(
      MembershipSubscription subscription) {
    MembershipPlan plan = subscription.getPlan();
    List<MembershipBenefit> benefits =
        plan.getId() == null
            ? List.of()
            : membershipBenefitRepository.findByPlanIdInAndActiveTrueOrderByIdAsc(
                List.of(plan.getId()));
    return new MembershipSubscriptionResponseDto(
        subscription.getId(),
        plan.getCode(),
        plan.getName(),
        subscription.getStartsAt(),
        subscription.getEndsAt(),
        subscription.getStatus(),
        toAudienceTypes(benefits));
  }

  private MembershipSubscriptionResponseDto toSubscriptionResponse(
      MembershipSubscription subscription, List<MembershipBenefit> benefits) {
    MembershipPlan plan = subscription.getPlan();
    return new MembershipSubscriptionResponseDto(
        subscription.getId(),
        plan.getCode(),
        plan.getName(),
        subscription.getStartsAt(),
        subscription.getEndsAt(),
        subscription.getStatus(),
        toAudienceTypes(benefits));
  }

  private List<BookingAudienceType> toAudienceTypes(List<MembershipBenefit> benefits) {
    return benefits.stream().map(MembershipBenefit::getAudienceType).distinct().toList();
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}
