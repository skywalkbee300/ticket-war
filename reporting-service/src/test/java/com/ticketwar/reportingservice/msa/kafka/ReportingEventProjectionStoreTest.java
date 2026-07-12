package com.ticketwar.reportingservice.msa.kafka;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.reportingservice.reporting.dto.ReportingOperationalProjectionRequestDto;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
  void project_shouldRejectIncompletePaymentEvent() throws Exception {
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

    assertThrows(IllegalArgumentException.class, () -> store.project(event));
  }

  @Test
  void project_shouldMarkSeatBookedWhenReservationIsConfirmed() throws Exception {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    ReportingEventProjectionStore store = new ReportingEventProjectionStore(jdbcTemplate, clock);
    var event =
        new KafkaDomainEventEnvelope(
            "evt-3",
            "reservation.confirmed.v1",
            1,
            OffsetDateTime.now(clock),
            "reservation-service",
            "RESERVATION",
            "30",
            "reservation:30:confirmed:v1",
            "trace-3",
            new ObjectMapper().readTree("{\"gameId\":10,\"seatId\":20}"));

    store.project(event);

    ArgumentCaptor<MapSqlParameterSource> parameters =
        ArgumentCaptor.forClass(MapSqlParameterSource.class);
    verify(jdbcTemplate).update(contains("INSERT INTO reporting_seats"), parameters.capture());
    assertEquals("BOOKED", parameters.getValue().getValue("status"));
    assertEquals(null, parameters.getValue().getValue("seatGrade"));
  }

  @Test
  void syncSeatSnapshots_shouldBatchUpsertAuthoritativeSeatGrades() {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    ReportingEventProjectionStore store = new ReportingEventProjectionStore(jdbcTemplate, clock);
    var updatedAt = OffsetDateTime.now(clock);

    store.syncSeatSnapshots(
        java.util.List.of(
            new com.ticketwar.reportingservice.reporting.dto.ReportingSeatProjectionItemDto(
                20L, 10L, "VIP", "AVAILABLE", updatedAt)));

    ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
    verify(jdbcTemplate)
        .batchUpdate(
            sql.capture(),
            isA(org.springframework.jdbc.core.namedparam.SqlParameterSource[].class));
    assertFalse(sql.getValue().contains("status = EXCLUDED.status"));
    org.junit.jupiter.api.Assertions.assertTrue(
        sql.getValue().contains("metadata_updated_at <= EXCLUDED.metadata_updated_at"));
  }

  @Test
  void project_shouldUpsertTicketReadModel() throws Exception {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    ReportingEventProjectionStore store = new ReportingEventProjectionStore(jdbcTemplate, clock);
    var event =
        new KafkaDomainEventEnvelope(
            "evt-ticket",
            "ticket.issued.v1",
            1,
            OffsetDateTime.now(clock),
            "ticket-service",
            "TICKET",
            "T-1",
            "ticket:T-1:issued:v1",
            "trace-ticket",
            new ObjectMapper()
                .readTree(
                    """
                    {
                      "ticketNumber":"T-1",
                      "gameId":10,
                      "seatId":20,
                      "ownerUserId":30,
                      "deliveryMethod":"MOBILE_QR"
                    }
                    """));

    store.project(event);

    ArgumentCaptor<MapSqlParameterSource> parameters =
        ArgumentCaptor.forClass(MapSqlParameterSource.class);
    verify(jdbcTemplate).update(contains("INSERT INTO reporting_tickets"), parameters.capture());
    assertEquals("ISSUED", parameters.getValue().getValue("status"));
    assertEquals(30L, parameters.getValue().getValue("ownerUserId"));
  }

  @Test
  void project_shouldRejectUnsupportedSubscribedEvent() throws Exception {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    ReportingEventProjectionStore store = new ReportingEventProjectionStore(jdbcTemplate, clock);
    var event =
        new KafkaDomainEventEnvelope(
            "evt-unsupported",
            "reporting.projection.refresh.requested.v1",
            1,
            OffsetDateTime.now(clock),
            "backend",
            "REPORTING",
            "refresh",
            "reporting:refresh:v1",
            "trace-refresh",
            new ObjectMapper().readTree("{}"));

    assertThrows(IllegalArgumentException.class, () -> store.project(event));
  }

  @Test
  void syncOperationalSnapshot_shouldUpsertLatestCounters() {
    Clock clock = Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC);
    ReportingEventProjectionStore store = new ReportingEventProjectionStore(jdbcTemplate, clock);
    OffsetDateTime updatedAt = OffsetDateTime.now(clock);

    store.syncOperationalSnapshot(
        new ReportingOperationalProjectionRequestDto("notification", 3, 0, updatedAt));

    verify(jdbcTemplate)
        .update(
            contains("INSERT INTO reporting_operational_failures"),
            isA(MapSqlParameterSource.class));
  }
}
