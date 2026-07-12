package com.ticketwar.reportingservice.msa.kafka;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@ExtendWith(MockitoExtension.class)
class ReportingEventProjectionStoreTest {

  @Mock private NamedParameterJdbcTemplate jdbcTemplate;

  @Test
  void project_shouldUpsertPaymentReadModel() throws Exception {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    ReportingEventProjectionStore store = new ReportingEventProjectionStore(jdbcTemplate, clock);
    var payload =
        new ObjectMapper()
            .readTree(
                """
                {
                  "paymentRequestId": "pay_1",
                  "gameId": 10,
                  "seatId": 20,
                  "amount": 12000,
                  "paymentStatus": "SUCCESS",
                  "bookingChannel": "ONLINE"
                }
                """);
    var event =
        new KafkaDomainEventEnvelope(
            "evt-1",
            "payment.succeeded.v1",
            1,
            OffsetDateTime.now(clock),
            "payment-service",
            "PAYMENT",
            "pay_1",
            "payment:pay_1:succeeded:v1",
            "trace-1",
            payload);

    store.project(event);

    verify(jdbcTemplate)
        .update(contains("INSERT INTO reporting_payments"), isA(MapSqlParameterSource.class));
  }

  @Test
  void project_shouldIgnoreIncompletePaymentEvent() throws Exception {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    ReportingEventProjectionStore store = new ReportingEventProjectionStore(jdbcTemplate, clock);
    var event =
        new KafkaDomainEventEnvelope(
            "evt-2",
            "payment.succeeded.v1",
            1,
            OffsetDateTime.now(clock),
            "payment-service",
            "PAYMENT",
            "pay_2",
            "payment:pay_2:succeeded:v1",
            "trace-2",
            new ObjectMapper().readTree("{}"));

    store.project(event);

    verify(jdbcTemplate, never())
        .update(contains("reporting_payments"), isA(MapSqlParameterSource.class));
  }
}
