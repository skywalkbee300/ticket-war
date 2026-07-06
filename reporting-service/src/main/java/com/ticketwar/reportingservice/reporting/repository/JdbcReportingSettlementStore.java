package com.ticketwar.reportingservice.reporting.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcReportingSettlementStore implements ReportingSettlementStore {

  private final NamedParameterJdbcTemplate jdbcTemplate;

  public JdbcReportingSettlementStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Optional<ReportingSettlementRecord> findByGameId(Long gameId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              "SELECT * FROM game_settlements WHERE game_id = :gameId",
              Map.of("gameId", gameId),
              this::mapSettlement));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public ReportingSettlementRecord upsertValidation(
      Long gameId,
      String validationStatus,
      int blockingIssueCount,
      int warningIssueCount,
      String validationMessage,
      OffsetDateTime now) {
    String sql =
        """
        INSERT INTO game_settlements (
          game_id, status, validation_status, blocking_issue_count, warning_issue_count,
          validation_message, created_at, updated_at
        )
        VALUES (
          :gameId, 'OPEN', :validationStatus, :blockingIssueCount, :warningIssueCount,
          :validationMessage, :now, :now
        )
        ON CONFLICT (game_id) DO UPDATE SET
          validation_status = EXCLUDED.validation_status,
          blocking_issue_count = EXCLUDED.blocking_issue_count,
          warning_issue_count = EXCLUDED.warning_issue_count,
          validation_message = EXCLUDED.validation_message,
          updated_at = EXCLUDED.updated_at
        RETURNING *
        """;
    return jdbcTemplate.queryForObject(
        sql,
        new MapSqlParameterSource()
            .addValue("gameId", gameId)
            .addValue("validationStatus", validationStatus)
            .addValue("blockingIssueCount", blockingIssueCount)
            .addValue("warningIssueCount", warningIssueCount)
            .addValue("validationMessage", validationMessage)
            .addValue("now", now),
        this::mapSettlement);
  }

  @Override
  public ReportingSettlementRecord close(
      Long gameId, Long adminId, String reason, OffsetDateTime now) {
    String sql =
        """
        INSERT INTO game_settlements (
          game_id, status, validation_status, blocking_issue_count, warning_issue_count,
          validation_message, closed_by, closed_at, reason, created_at, updated_at
        )
        VALUES (
          :gameId, 'CLOSED', 'PASS', 0, 0, '정산 마감 가능한 상태입니다.',
          :adminId, :now, :reason, :now, :now
        )
        ON CONFLICT (game_id) DO UPDATE SET
          status = 'CLOSED',
          validation_status = 'PASS',
          blocking_issue_count = 0,
          warning_issue_count = 0,
          validation_message = '정산 마감 가능한 상태입니다.',
          closed_by = :adminId,
          closed_at = :now,
          reason = :reason,
          updated_at = :now
        RETURNING *
        """;
    return jdbcTemplate.queryForObject(
        sql,
        new MapSqlParameterSource()
            .addValue("gameId", gameId)
            .addValue("adminId", adminId)
            .addValue("reason", reason)
            .addValue("now", now),
        this::mapSettlement);
  }

  @Override
  public ReportingSettlementRecord reopen(
      Long gameId, Long adminId, String reason, OffsetDateTime now) {
    String sql =
        """
        INSERT INTO game_settlements (
          game_id, status, validation_status, blocking_issue_count, warning_issue_count,
          validation_message, reopened_by, reopened_at, reason, created_at, updated_at
        )
        VALUES (
          :gameId, 'OPEN', 'WARNING', 0, 0, '정산 재검증이 필요합니다.',
          :adminId, :now, :reason, :now, :now
        )
        ON CONFLICT (game_id) DO UPDATE SET
          status = 'OPEN',
          validation_status = 'WARNING',
          blocking_issue_count = 0,
          warning_issue_count = 0,
          validation_message = '정산 재검증이 필요합니다.',
          reopened_by = :adminId,
          reopened_at = :now,
          reason = :reason,
          updated_at = :now
        RETURNING *
        """;
    return jdbcTemplate.queryForObject(
        sql,
        new MapSqlParameterSource()
            .addValue("gameId", gameId)
            .addValue("adminId", adminId)
            .addValue("reason", reason)
            .addValue("now", now),
        this::mapSettlement);
  }

  @Override
  public void recordAuditLog(
      Long actorId,
      String actorRole,
      String action,
      String targetType,
      String targetId,
      String reason,
      String traceId,
      OffsetDateTime now) {
    jdbcTemplate.update(
        """
        INSERT INTO admin_audit_logs (
          actor_id, actor_role, action, target_type, target_id, reason, trace_id, created_at
        )
        VALUES (
          :actorId, :actorRole, :action, :targetType, :targetId, :reason, :traceId, :now
        )
        """,
        new MapSqlParameterSource()
            .addValue("actorId", actorId)
            .addValue("actorRole", actorRole)
            .addValue("action", action)
            .addValue("targetType", targetType)
            .addValue("targetId", targetId)
            .addValue("reason", reason)
            .addValue("traceId", traceId)
            .addValue("now", now));
  }

  private ReportingSettlementRecord mapSettlement(ResultSet rs, int rowNum) throws SQLException {
    return new ReportingSettlementRecord(
        rs.getLong("game_id"),
        rs.getString("status"),
        rs.getString("validation_status"),
        rs.getInt("blocking_issue_count"),
        rs.getInt("warning_issue_count"),
        rs.getString("validation_message"),
        nullableLong(rs, "closed_by"),
        rs.getObject("closed_at", OffsetDateTime.class),
        nullableLong(rs, "reopened_by"),
        rs.getObject("reopened_at", OffsetDateTime.class),
        rs.getString("reason"),
        rs.getObject("updated_at", OffsetDateTime.class));
  }

  private Long nullableLong(ResultSet rs, String column) throws SQLException {
    long value = rs.getLong(column);
    return rs.wasNull() ? null : value;
  }
}
