package com.ticketwar.paymentservice.saga;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SagaEventRecoveryWorker {
  private static final org.slf4j.Logger log =
      org.slf4j.LoggerFactory.getLogger(SagaEventRecoveryWorker.class);
  private final NamedParameterJdbcTemplate jdbc;
  private final KafkaPaymentSagaEventConsumer consumer;
  private final PaymentSagaWatchdogProperties properties;
  private final Clock clock;

  public SagaEventRecoveryWorker(
      NamedParameterJdbcTemplate jdbc,
      KafkaPaymentSagaEventConsumer consumer,
      PaymentSagaWatchdogProperties properties,
      Clock clock) {
    this.jdbc = jdbc;
    this.consumer = consumer;
    this.properties = properties;
    this.clock = clock;
  }

  @Scheduled(fixedDelayString = "${app.msa.saga.watchdog.poll-ms:30000}")
  public void recoverAbandonedEvents() {
    if (!properties.isEnabled()) return;
    var messages =
        jdbc.queryForList(
            "SELECT payload_json FROM payment_saga_events WHERE status='PROCESSING' AND updated_at<=:stale ORDER BY updated_at,event_id LIMIT :limit",
            Map.of(
                "stale",
                OffsetDateTime.now(clock).minusSeconds(300),
                "limit",
                Math.max(1, Math.min(properties.getBatchSize(), 500))),
            String.class);
    for (String message : messages) {
      try {
        consumer.consume(message);
      } catch (Exception e) {
        log.warn("Abandoned Saga event recovery failed; original payload remains in ledger", e);
      }
    }
  }
}
