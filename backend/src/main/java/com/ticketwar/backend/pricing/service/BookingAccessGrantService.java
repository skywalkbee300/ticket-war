package com.ticketwar.backend.pricing.service;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.pricing.entity.BookingAccessGrant;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingAccessGrantService {

  private final BookingAccessGrantRepository bookingAccessGrantRepository;

  public BookingAccessGrantService(BookingAccessGrantRepository bookingAccessGrantRepository) {
    this.bookingAccessGrantRepository = bookingAccessGrantRepository;
  }

  @Transactional(readOnly = true)
  public BookingAudienceType resolveAudienceType(Long userId, Game game, OffsetDateTime now) {
    if (userId == null || game == null) {
      return BookingAudienceType.GENERAL;
    }

    return bookingAccessGrantRepository.findByUserIdAndActiveTrue(userId).stream()
        .filter(grant -> grant.isActiveAt(game.getId(), now))
        .findFirst()
        .map(BookingAccessGrant::getAudienceType)
        .orElse(BookingAudienceType.GENERAL);
  }

  @Transactional(readOnly = true)
  public boolean hasPriorityAccess(Long userId, Game game, OffsetDateTime now) {
    return resolveAudienceType(userId, game, now) != BookingAudienceType.GENERAL;
  }
}
