package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.reservation.entity.Reservation;
import java.time.OffsetDateTime;

public interface PaymentResalePort {

  Reservation acceptOfferForPayment(Long userId, Long offerId, OffsetDateTime checkoutExpiresAt);

  void expireOfferForAcceptanceAttempt(Long userId, Long offerId);

  boolean issueOfferForReleasedSeat(Seat seat);

  boolean releaseAcceptedOfferForPaymentAbandonment(Reservation reservation);

  boolean isOfferExpired(BusinessException exception);
}
