package com.ticketwar.paymentservice.saga;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

class JdbcPaymentSagaStoreTest {

  @Test
  void claimEventReclaimsFailedAndExpiredProcessingWithNewLease() {
    NamedParameterJdbcTemplate jdbcTemplate =
        org.mockito.Mockito.mock(NamedParameterJdbcTemplate.class);
    JdbcPaymentSagaStore store = new JdbcPaymentSagaStore(jdbcTemplate);
    when(jdbcTemplate.update(any(String.class), any(SqlParameterSource.class))).thenReturn(1);

    boolean claimed =
        store.claimEvent(
            "event-1",
            "reservation.confirmed.v1",
            "{}",
            OffsetDateTime.parse("2026-07-13T00:00:00Z"),
            "lease-1");

    assertThat(claimed).isTrue();
    ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
    verify(jdbcTemplate).update(sqlCaptor.capture(), any(SqlParameterSource.class));
    assertThat(sqlCaptor.getValue())
        .contains("ON CONFLICT (event_id) DO UPDATE")
        .contains("payment_saga_events.status = 'FAILED'")
        .contains("payment_saga_events.updated_at <= :staleBefore")
        .contains("lease_token = EXCLUDED.lease_token");
  }
}
