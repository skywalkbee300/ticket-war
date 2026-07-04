package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.notification.service.UserNotificationService;
import com.ticketwar.backend.payment.entity.Payment;
import org.springframework.stereotype.Component;

@Component
public class PaymentNotificationAdapter implements PaymentNotificationPort {

  private final UserNotificationService userNotificationService;

  public PaymentNotificationAdapter(UserNotificationService userNotificationService) {
    this.userNotificationService = userNotificationService;
  }

  @Override
  public void notifyPaymentSuccess(Payment payment) {
    userNotificationService.notifyPaymentSuccess(payment);
  }

  @Override
  public void notifyRefundCompleted(Payment payment, String reason) {
    userNotificationService.notifyRefundCompleted(payment, reason);
  }

  @Override
  public void notifyPaymentCancelled(Payment payment, String reason) {
    userNotificationService.notifyPaymentCancelled(payment, reason);
  }
}
