package com.ticketwar.backend.membership.service;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.membership.entity.MembershipBenefit;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import com.ticketwar.backend.membership.repository.MembershipBenefitRepository;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MembershipEligibilityService {

  private final MembershipBenefitRepository membershipBenefitRepository;

  public MembershipEligibilityService(MembershipBenefitRepository membershipBenefitRepository) {
    this.membershipBenefitRepository = membershipBenefitRepository;
  }

  @Transactional(readOnly = true)
  public BookingAudienceType resolveAudienceType(Long userId, Game game, OffsetDateTime now) {
    if (userId == null
        || game == null
        || game.getStartsAt() == null
        || MembershipSeason.yearOf(game.getStartsAt()) != MembershipSeason.yearOf(now)) {
      return BookingAudienceType.GENERAL;
    }

    return membershipBenefitRepository
        .findActiveBenefitsByUserId(userId, now, MembershipSubscriptionStatus.ACTIVE)
        .stream()
        .filter(benefit -> MembershipSeason.teamPlan(benefit.getPlan().getCode()))
        .filter(benefit -> benefit.getPlan().appliesToHomeTeam(game.getHomeTeam()))
        .filter(
            benefit ->
                benefit.getAudienceType() == BookingAudienceType.PRESALE
                    || benefit.getAudienceType() == BookingAudienceType.SEASON_TICKET_HOLDER)
        .filter(benefit -> benefit.isActiveAt(game.getId(), now))
        .map(MembershipBenefit::getAudienceType)
        .reduce(BookingAudienceType.GENERAL, this::pickHigherPriority);
  }

  public BookingAudienceType pickHigherPriority(
      BookingAudienceType current, BookingAudienceType candidate) {
    if (priorityOf(candidate) > priorityOf(current)) {
      return candidate;
    }
    return current == null ? BookingAudienceType.GENERAL : current;
  }

  private int priorityOf(BookingAudienceType audienceType) {
    if (audienceType == null) {
      return 0;
    }
    return switch (audienceType) {
      case EARLY_PRESALE -> 60;
      case SEASON_TICKET_HOLDER -> 55;
      case RESERVED_SEAT_HOLDER -> 50;
      case PRESALE -> 40;
      case INVITATION_GUEST -> 30;
      case GROUP_BOOKING_MANAGER -> 20;
      case GENERAL -> 0;
    };
  }
}
