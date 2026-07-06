package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.payment.entity.Payment;

public interface PaymentNotificationPort {

  void notifyPaymentSuccess(Payment payment);

  void notifyPaymentFailed(Payment payment, String reason);

  void notifyRefundCompleted(Payment payment, String reason);

  void notifyPaymentCancelled(Payment payment, String reason);
}
