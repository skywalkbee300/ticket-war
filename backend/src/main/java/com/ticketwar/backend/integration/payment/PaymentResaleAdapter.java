package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.resale.exception.ResaleErrorCode;
import com.ticketwar.backend.resale.service.ResaleService;
import com.ticketwar.backend.reservation.entity.Reservation;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

@Component
public class PaymentResaleAdapter implements PaymentResalePort {

  private final ResaleService resaleService;

  public PaymentResaleAdapter(ResaleService resaleService) {
    this.resaleService = resaleService;
  }

  @Override
  public Reservation acceptOfferForPayment(
      Long userId, Long offerId, OffsetDateTime checkoutExpiresAt) {
    return resaleService.acceptOfferForPayment(userId, offerId, checkoutExpiresAt);
  }

  @Override
  public void expireOfferForAcceptanceAttempt(Long userId, Long offerId) {
    resaleService.expireOfferForAcceptanceAttempt(userId, offerId);
  }

  @Override
  public boolean issueOfferForReleasedSeat(Seat seat) {
    return resaleService.issueOfferForReleasedSeat(seat);
  }

  @Override
  public boolean releaseAcceptedOfferForPaymentAbandonment(Reservation reservation) {
    return resaleService.releaseAcceptedOfferForPaymentAbandonment(reservation);
  }

  @Override
  public boolean isOfferExpired(BusinessException exception) {
    return exception.getErrorCode() == ResaleErrorCode.RESALE_OFFER_EXPIRED;
  }
}
