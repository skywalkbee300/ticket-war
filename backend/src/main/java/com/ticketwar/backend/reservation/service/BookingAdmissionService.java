package com.ticketwar.backend.reservation.service;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.pricing.service.BookingAccessGrantService;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingAdmissionService {
  private final GameRepository games;
  private final ReservationPolicyService policies;
  private final BookingAccessGrantService grants;
  private final Clock clock;

  public BookingAdmissionService(
      GameRepository games,
      ReservationPolicyService policies,
      BookingAccessGrantService grants,
      Clock clock) {
    this.games = games;
    this.policies = policies;
    this.grants = grants;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public void validate(Long userId, Long gameId) {
    var game =
        games.findById(gameId).orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    var policy = policies.resolveForGame(game);
    var now = OffsetDateTime.now(clock);
    if (game.getStatus() != GameStatus.SCHEDULED
        || !now.isBefore(game.getStartsAt().minusMinutes(policy.closeMinutesBeforeGame()))) {
      throw new BusinessException(ReservationErrorCode.RESERVATION_BOOKING_CLOSED);
    }
    var open =
        BaseballBookingSchedule.generalOpenAt(game.getStartsAt(), policy.openMinutesBeforeGame());
    if (grants.resolveAudienceType(userId, game, now) != BookingAudienceType.GENERAL)
      open = open.minusHours(1);
    if (now.isBefore(open))
      throw new BusinessException(ReservationErrorCode.RESERVATION_BOOKING_NOT_OPEN);
  }
}
