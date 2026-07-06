package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.payment.entity.Payment;
import java.time.OffsetDateTime;

public interface ReservationPaymentPort {

  PaymentReservationTransitionResult confirmForPaymentSuccess(Payment payment);

  PaymentReservationTransitionResult expireForPaymentHoldExpired(Payment payment);

  PaymentReservationTransitionResult failForPaymentFailure(Payment payment);

  PaymentReservationTransitionResult cancelForPaymentCancellation(Payment payment);

  boolean isHoldExpired(Payment payment, OffsetDateTime now);

  boolean isSeatHeldForPayment(Payment payment);

  PaymentReservationTransitionResult snapshot(Payment payment);
}
