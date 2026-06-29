package com.ticketwar.backend.pricing.service;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.membership.service.MembershipEligibilityService;
import com.ticketwar.backend.pricing.entity.BookingAccessGrant;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingAccessGrantService {

  private final BookingAccessGrantRepository bookingAccessGrantRepository;
  private final MembershipEligibilityService membershipEligibilityService;

  public BookingAccessGrantService(
      BookingAccessGrantRepository bookingAccessGrantRepository,
      MembershipEligibilityService membershipEligibilityService) {
    this.bookingAccessGrantRepository = bookingAccessGrantRepository;
    this.membershipEligibilityService = membershipEligibilityService;
  }

  @Transactional(readOnly = true)
  public BookingAudienceType resolveAudienceType(Long userId, Game game, OffsetDateTime now) {
    if (userId == null || game == null) {
      return BookingAudienceType.GENERAL;
    }

    BookingAudienceType manualAudienceType =
        bookingAccessGrantRepository.findByUserIdAndActiveTrue(userId).stream()
            .filter(grant -> grant.isActiveAt(game.getId(), now))
            .map(BookingAccessGrant::getAudienceType)
            .reduce(BookingAudienceType.GENERAL, membershipEligibilityService::pickHigherPriority);
    BookingAudienceType membershipAudienceType =
        membershipEligibilityService.resolveAudienceType(userId, game, now);

    return membershipEligibilityService.pickHigherPriority(
        manualAudienceType, membershipAudienceType);
  }

  @Transactional(readOnly = true)
  public boolean hasPriorityAccess(Long userId, Game game, OffsetDateTime now) {
    return resolveAudienceType(userId, game, now) != BookingAudienceType.GENERAL;
  }
}
