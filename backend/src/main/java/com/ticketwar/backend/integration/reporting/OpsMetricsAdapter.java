package com.ticketwar.backend.integration.reporting;

import com.ticketwar.backend.reporting.service.OpsMetrics;
import org.springframework.stereotype.Component;

@Component
public class OpsMetricsAdapter implements OperationalMetricsPort {

  @Override
  public void holdSucceeded() {
    OpsMetrics.holdSucceeded();
  }

  @Override
  public void holdFailed() {
    OpsMetrics.holdFailed();
  }

  @Override
  public void paymentSucceeded() {
    OpsMetrics.paymentSucceeded();
  }

  @Override
  public void paymentFailed() {
    OpsMetrics.paymentFailed();
  }

  @Override
  public void paymentCancelled() {
    OpsMetrics.paymentCancelled();
  }

  @Override
  public void webhookDuplicate() {
    OpsMetrics.webhookDuplicate();
  }

  @Override
  public void webhookFailed() {
    OpsMetrics.webhookFailed();
  }

  @Override
  public void notificationRetried(String channel) {
    OpsMetrics.notificationRetried(channel);
  }

  @Override
  public void notificationFailed(String channel) {
    OpsMetrics.notificationFailed(channel);
  }
}
