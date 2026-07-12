package com.ticketwar.reportingservice.reporting.repository;

import com.ticketwar.reportingservice.common.BookingChannel;
import com.ticketwar.reportingservice.common.GameStatus;
import com.ticketwar.reportingservice.common.SeatGrade;
import com.ticketwar.reportingservice.reporting.port.ReportingReadPort;
import com.ticketwar.reportingservice.reporting.projection.ReportingDashboardFailureSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingDashboardGameSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingGameSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentStatus;
import com.ticketwar.reportingservice.reporting.projection.ReportingSeatSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingSettlementSnapshot;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReportingJdbcReadRepository implements ReportingReadPort {

  private static final String GAME_SELECT =
      """
      SELECT game_id AS id, home_team, away_team, stadium_name, starts_at, status
      FROM reporting_games
      """;

  private final NamedParameterJdbcTemplate jdbcTemplate;
  private final ReportingReservationPolicyProperties reservationPolicyProperties;

  public ReportingJdbcReadRepository(
      NamedParameterJdbcTemplate jdbcTemplate,
      ReportingReservationPolicyProperties reservationPolicyProperties) {
    this.jdbcTemplate = jdbcTemplate;
    this.reservationPolicyProperties = reservationPolicyProperties;
  }

  @Override
  public List<ReportingGameSnapshot> findOpsReportGames(
      OffsetDateTime from, OffsetDateTime to, GameStatus status) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    StringBuilder sql = new StringBuilder(GAME_SELECT + " WHERE 1 = 1");
    if (from != null) {
      sql.append(" AND starts_at >= :from");
      params.addValue("from", from);
    }
    if (to != null) {
      sql.append(" AND starts_at <= :to");
      params.addValue("to", to);
    }
    if (status != null) {
      sql.append(" AND status = :status");
      params.addValue("status", status.name());
    }
    sql.append(" ORDER BY starts_at ASC, id ASC");
    return jdbcTemplate.query(sql.toString(), params, this::mapGame);
  }

  @Override
  public Optional<ReportingGameSnapshot> findGameById(Long gameId) {
    if (gameId == null) {
      return Optional.empty();
    }
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              GAME_SELECT + " WHERE game_id = :gameId", Map.of("gameId", gameId), this::mapGame));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public List<ReportingDashboardGameSnapshot> findDashboardOpenStatusGames(int limit) {
    if (limit <= 0) {
      return List.of();
    }
    String sql =
        """
        SELECT
          g.game_id AS id,
          g.home_team,
          g.away_team,
          g.stadium_name,
          g.starts_at,
          g.status,
          COALESCE(g.open_minutes_before_game, :defaultOpenMinutes) AS open_minutes_before_game,
          COALESCE(g.close_minutes_before_game, :defaultCloseMinutes) AS close_minutes_before_game
        FROM reporting_games g
        ORDER BY g.starts_at ASC, g.game_id ASC
        LIMIT :limit
        """;
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("limit", limit)
            .addValue("defaultOpenMinutes", reservationPolicyProperties.getOpenMinutesBeforeGame())
            .addValue(
                "defaultCloseMinutes", reservationPolicyProperties.getCloseMinutesBeforeGame());
    return jdbcTemplate.query(sql, params, this::mapDashboardGame);
  }

  @Override
  public List<ReportingSeatSnapshot> findSeatsByGameIds(Collection<Long> gameIds) {
    if (gameIds == null || gameIds.isEmpty()) {
      return List.of();
    }
    String sql =
        "SELECT game_id, seat_grade AS grade FROM reporting_seats WHERE game_id IN (:gameIds)";
    return jdbcTemplate.query(sql, Map.of("gameIds", gameIds), this::mapSeat);
  }

  @Override
  public List<ReportingPaymentSnapshot> findOpsReportPayments(Collection<Long> gameIds) {
    if (gameIds == null || gameIds.isEmpty()) {
      return List.of();
    }
    String sql =
        paymentSelect()
            + """
            WHERE game_id IN (:gameIds)
              AND status IN ('SUCCESS', 'CANCELLED')
            ORDER BY game_id ASC, payment_request_id ASC
            """;
    return jdbcTemplate.query(sql, Map.of("gameIds", gameIds), this::mapPayment);
  }

  @Override
  public List<ReportingPaymentSnapshot> findReconciliationPayments(
      Long gameId, OffsetDateTime from, OffsetDateTime to) {
    String paymentTime = "occurred_at";
    StringBuilder sql = new StringBuilder(paymentSelect() + " WHERE 1 = 1");
    MapSqlParameterSource params = new MapSqlParameterSource();
    if (gameId != null) {
      sql.append(" AND game_id = :gameId");
      params.addValue("gameId", gameId);
    }
    if (from != null) {
      sql.append(" AND ").append(paymentTime).append(" >= :from");
      params.addValue("from", from);
    }
    if (to != null) {
      sql.append(" AND ").append(paymentTime).append(" <= :to");
      params.addValue("to", to);
    }
    sql.append(" ORDER BY ").append(paymentTime).append(" ASC, payment_request_id ASC");
    return jdbcTemplate.query(sql.toString(), params, this::mapPayment);
  }

  @Override
  public List<ReportingSettlementSnapshot> findSettlementsByGameIds(Collection<Long> gameIds) {
    if (gameIds == null || gameIds.isEmpty()) {
      return List.of();
    }
    String sql =
        """
        SELECT game_id, status, validation_status, closed_at
        FROM game_settlements
        WHERE game_id IN (:gameIds)
        """;
    return jdbcTemplate.query(sql, Map.of("gameIds", gameIds), this::mapSettlement);
  }

  @Override
  public ReportingDashboardFailureSnapshot findDashboardFailures() {
    Long notificationFailures = failureCount("notification");
    Long pendingInquiries = pendingCount("support-inquiry");
    return new ReportingDashboardFailureSnapshot(
        notificationFailures == null ? 0L : notificationFailures,
        pendingInquiries == null ? 0L : pendingInquiries);
  }

  private Long failureCount(String source) {
    return jdbcTemplate.queryForObject(
        """
        SELECT COALESCE(
          (SELECT failure_count FROM reporting_operational_failures WHERE source = :source), 0
        )
        """,
        Map.of("source", source),
        Long.class);
  }

  private Long pendingCount(String source) {
    return jdbcTemplate.queryForObject(
        """
        SELECT COALESCE(
          (SELECT pending_count FROM reporting_operational_failures WHERE source = :source), 0
        )
        """,
        Map.of("source", source),
        Long.class);
  }

  private String paymentSelect() {
    return """
        SELECT
          payment_request_id,
          provider_transaction_id,
          status,
          amount,
          payment_method_type,
          booking_channel,
          game_id,
          seat_grade
        FROM reporting_payments
        """;
  }

  private ReportingGameSnapshot mapGame(ResultSet rs, int rowNum) throws SQLException {
    return new ReportingGameSnapshot(
        rs.getLong("id"),
        rs.getString("home_team"),
        rs.getString("away_team"),
        rs.getString("stadium_name"),
        rs.getObject("starts_at", OffsetDateTime.class),
        GameStatus.from(rs.getString("status")));
  }

  private ReportingDashboardGameSnapshot mapDashboardGame(ResultSet rs, int rowNum)
      throws SQLException {
    return new ReportingDashboardGameSnapshot(
        rs.getLong("id"),
        rs.getString("home_team"),
        rs.getString("away_team"),
        rs.getString("stadium_name"),
        rs.getObject("starts_at", OffsetDateTime.class),
        GameStatus.from(rs.getString("status")),
        rs.getLong("open_minutes_before_game"),
        rs.getLong("close_minutes_before_game"));
  }

  private ReportingSeatSnapshot mapSeat(ResultSet rs, int rowNum) throws SQLException {
    return new ReportingSeatSnapshot(rs.getLong("game_id"), SeatGrade.from(rs.getString("grade")));
  }

  private ReportingPaymentSnapshot mapPayment(ResultSet rs, int rowNum) throws SQLException {
    return new ReportingPaymentSnapshot(
        rs.getString("payment_request_id"),
        rs.getString("provider_transaction_id"),
        ReportingPaymentStatus.from(rs.getString("status")),
        rs.getInt("amount"),
        ReportingPaymentMethodType.from(rs.getString("payment_method_type")),
        BookingChannel.from(rs.getString("booking_channel")),
        rs.getLong("game_id"),
        SeatGrade.from(rs.getString("seat_grade")));
  }

  private ReportingSettlementSnapshot mapSettlement(ResultSet rs, int rowNum) throws SQLException {
    return new ReportingSettlementSnapshot(
        rs.getLong("game_id"),
        rs.getString("status"),
        rs.getString("validation_status"),
        rs.getObject("closed_at", OffsetDateTime.class));
  }
}
