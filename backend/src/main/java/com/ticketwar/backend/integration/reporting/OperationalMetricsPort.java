package com.ticketwar.backend.integration.reporting;

public interface OperationalMetricsPort {

  void holdSucceeded();

  void holdFailed();

  void paymentSucceeded();

  void paymentFailed();

  void paymentCancelled();

  void webhookDuplicate();

  void webhookFailed();

  void notificationRetried(String channel);

  void notificationFailed(String channel);
}
