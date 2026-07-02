package com.ticketwar.backend.reporting.service;

import io.micrometer.core.instrument.Metrics;

public final class OpsMetrics {

  private static final String METRIC_PREFIX = "ticketwar.";

  private OpsMetrics() {}

  public static void holdSucceeded() {
    increment("hold", "result", "success");
  }

  public static void holdFailed() {
    increment("hold", "result", "failure");
  }

  public static void paymentSucceeded() {
    increment("payment", "result", "success");
  }

  public static void paymentFailed() {
    increment("payment", "result", "failure");
  }

  public static void paymentCancelled() {
    increment("payment", "result", "cancelled");
  }

  public static void webhookDuplicate() {
    increment("webhook", "result", "duplicate");
  }

  public static void webhookFailed() {
    increment("webhook", "result", "failure");
  }

  public static void notificationRetried(String channel) {
    increment("notification.retry", "channel", normalizeChannel(channel));
  }

  public static void notificationFailed(String channel) {
    increment("notification.failure", "channel", normalizeChannel(channel));
  }

  private static void increment(String name, String tagName, String tagValue) {
    Metrics.counter(METRIC_PREFIX + name, tagName, tagValue).increment();
  }

  private static String normalizeChannel(String channel) {
    if (channel == null || channel.isBlank()) {
      return "unknown";
    }
    return channel.trim().toLowerCase();
  }
}
