package com.ticketwar.ticketservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@ExtendWith(MockitoExtension.class)
class KafkaConsumerInboxStoreTest {

  private static final OffsetDateTime NOW =
      OffsetDateTime.ofInstant(Instant.parse("2026-07-10T12:00:00Z"), ZoneOffset.UTC);

  @Mock private NamedParameterJdbcTemplate jdbcTemplate;

  private KafkaConsumerInboxStore store;

  @BeforeEach
  void setUp() {
    store =
        new KafkaConsumerInboxStore(
            jdbcTemplate, Clock.fixed(NOW.toInstant(), ZoneOffset.UTC), 300);
  }

  @Test
  void start_shouldReclaimExpiredProcessingEvent() {
    when(jdbcTemplate.update(startsWith("INSERT"), any(MapSqlParameterSource.class))).thenReturn(0);
    whenInboxLease(KafkaConsumerInboxStatus.PROCESSING.name(), NOW.minusSeconds(301));
    when(jdbcTemplate.update(startsWith("UPDATE"), any(MapSqlParameterSource.class))).thenReturn(1);

    assertThat(store.start(event(), "ticket-service")).isTrue();

    verify(jdbcTemplate).update(startsWith("UPDATE"), any(MapSqlParameterSource.class));
  }

  @Test
  void start_shouldSkipFreshProcessingEvent() {
    when(jdbcTemplate.update(startsWith("INSERT"), any(MapSqlParameterSource.class))).thenReturn(0);
    whenInboxLease(KafkaConsumerInboxStatus.PROCESSING.name(), NOW.minusSeconds(299));

    assertThat(store.start(event(), "ticket-service")).isFalse();

    verify(jdbcTemplate, never()).update(startsWith("UPDATE"), any(MapSqlParameterSource.class));
  }

  private void whenInboxLease(String status, OffsetDateTime updatedAt) {
    when(jdbcTemplate.query(
            startsWith("SELECT"),
            any(MapSqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
        .thenAnswer(
            invocation -> {
              RowMapper<Object> mapper = invocation.getArgument(2);
              ResultSet resultSet = org.mockito.Mockito.mock(ResultSet.class);
              when(resultSet.getString("status")).thenReturn(status);
              when(resultSet.getObject("updated_at", OffsetDateTime.class)).thenReturn(updatedAt);
              return List.of(mapper.mapRow(resultSet, 0));
            });
  }

  private KafkaDomainEventEnvelope event() {
    return new KafkaDomainEventEnvelope(
        "evt-1",
        "payment.succeeded.v1",
        1,
        NOW,
        "payment-service",
        "payment",
        "1",
        "dedupe-1",
        "trace-1",
        null);
  }
}
