package com.ticketwar.reportingservice.reporting.repository;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.reportingservice.reporting.projection.ReportingDashboardGameSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingGameSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@ExtendWith(MockitoExtension.class)
class ReportingJdbcReadRepositoryTest {

  @Mock private NamedParameterJdbcTemplate jdbcTemplate;

  @Test
  void findGameById_shouldQueryProjectionPrimaryKey() {
    ReportingJdbcReadRepository repository = repository();
    doThrow(new EmptyResultDataAccessException(1))
        .when(jdbcTemplate)
        .queryForObject(
            anyString(),
            anyMap(),
            org.mockito.ArgumentMatchers.<RowMapper<ReportingGameSnapshot>>any());

    repository.findGameById(10L);

    ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
    verify(jdbcTemplate)
        .queryForObject(
            sql.capture(),
            anyMap(),
            org.mockito.ArgumentMatchers.<RowMapper<ReportingGameSnapshot>>any());
    assertTrue(sql.getValue().contains("WHERE game_id = :gameId"));
  }

  @Test
  void findDashboardOpenStatusGames_shouldUseProjectionPrimaryKeyForAliasAndOrder() {
    ReportingJdbcReadRepository repository = repository();
    when(jdbcTemplate.query(
            anyString(),
            any(MapSqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<ReportingDashboardGameSnapshot>>any()))
        .thenReturn(List.of());

    repository.findDashboardOpenStatusGames(5);

    ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
    verify(jdbcTemplate)
        .query(
            sql.capture(),
            any(MapSqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<ReportingDashboardGameSnapshot>>any());
    assertTrue(sql.getValue().contains("g.game_id AS id"));
    assertTrue(sql.getValue().contains("g.game_id ASC"));
  }

  private ReportingJdbcReadRepository repository() {
    return new ReportingJdbcReadRepository(
        jdbcTemplate, new ReportingReservationPolicyProperties());
  }
}
