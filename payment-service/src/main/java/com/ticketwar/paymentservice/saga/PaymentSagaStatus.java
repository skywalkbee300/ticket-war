package com.ticketwar.paymentservice.saga;

public enum PaymentSagaStatus {
  WAITING_RESERVATION,
  WAITING_TICKET,
  COMPLETED,
  COMPENSATING,
  COMPENSATED,
  MANUAL_REQUIRED
}
