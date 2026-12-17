package com.ticketwar.paymentservice.payment.toss;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;

@RestController
public class TossWebhookController {
  private final TossCheckoutService service;

  public TossWebhookController(TossCheckoutService service) {
    this.service = service;
  }

  @PostMapping("/api/v1/payments/toss/webhook")
  public void webhook(
      @RequestBody JsonNode event,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    if (!"PAYMENT_STATUS_CHANGED".equals(event.path("eventType").asText())) return;
    // Never trust webhook status/amount; re-query the provider using server credentials.
    service.reconcileWebhook(
        event.path("data").path("orderId").asText(null),
        event.path("data").path("paymentKey").asText(null),
        traceId);
  }
}
