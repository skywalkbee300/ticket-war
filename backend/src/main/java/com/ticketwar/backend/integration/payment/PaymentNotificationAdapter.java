package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.payment.entity.Payment;
import org.springframework.stereotype.Component;

@Component
public class PaymentNotificationAdapter implements PaymentNotificationPort {

  private final NotificationRequestPort notificationRequestPort;

  public PaymentNotificationAdapter(NotificationRequestPort notificationRequestPort) {
    this.notificationRequestPort = notificationRequestPort;
  }

  @Override
  public void notifyPaymentSuccess(Payment payment) {
    notificationRequestPort.notifyPaymentSuccess(payment);
  }

  @Override
  public void notifyPaymentFailed(Payment payment, String reason) {
    notificationRequestPort.notifyPaymentFailed(payment, reason);
  }

  @Override
  public void notifyRefundCompleted(Payment payment, String reason) {
    notificationRequestPort.notifyRefundCompleted(payment, reason);
  }

  @Override
  public void notifyPaymentCancelled(Payment payment, String reason) {
    notificationRequestPort.notifyPaymentCancelled(payment, reason);
  }
}
