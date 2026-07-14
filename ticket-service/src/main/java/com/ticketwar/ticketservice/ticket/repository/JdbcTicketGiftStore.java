package com.ticketwar.ticketservice.ticket.repository;

import com.ticketwar.ticketservice.ticket.domain.TicketGiftStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTicketGiftStore implements TicketGiftStore {

  private static final String SELECT_GIFT =
      """
      SELECT ticket_number, from_user_id, to_user_id, status, requested_at, responded_at,
             expires_at, gifted_at, message
      FROM ticket_gifts
      """;

  private final NamedParameterJdbcTemplate jdbcTemplate;

  public JdbcTicketGiftStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Optional<TicketGiftRecord> findByTicketNumber(String ticketNumber) {
    return findOne(
        SELECT_GIFT + " WHERE ticket_number = :ticketNumber", Map.of("ticketNumber", ticketNumber));
  }

  @Override
  public Optional<TicketGiftRecord> findByTicketNumberForUpdate(String ticketNumber) {
    return findOne(
        SELECT_GIFT + " WHERE ticket_number = :ticketNumber FOR UPDATE",
        Map.of("ticketNumber", ticketNumber));
  }

  @Override
  public Map<String, TicketGiftRecord> findByTicketNumbers(Collection<String> ticketNumbers) {
    if (ticketNumbers == null || ticketNumbers.isEmpty()) {
      return Map.of();
    }
    Map<String, TicketGiftRecord> result = new LinkedHashMap<>();
    jdbcTemplate
        .query(
            SELECT_GIFT + " WHERE ticket_number IN (:ticketNumbers)",
            Map.of("ticketNumbers", ticketNumbers),
            this::mapGift)
        .forEach(gift -> result.put(gift.ticketNumber(), gift));
    return result;
  }

  @Override
  public List<String> findExpiredTicketNumbers(OffsetDateTime now, int limit) {
    return jdbcTemplate.queryForList(
        """
        SELECT ticket_number
        FROM ticket_gifts
        WHERE status = 'PENDING'
          AND expires_at IS NOT NULL
          AND expires_at <= :now
        ORDER BY expires_at ASC, ticket_number ASC
        LIMIT :limit
        """,
        new MapSqlParameterSource().addValue("now", now).addValue("limit", Math.max(1, limit)),
        String.class);
  }

  @Override
  public TicketGiftRecord requestGift(
      String ticketNumber,
      Long fromUserId,
      Long toUserId,
      String message,
      OffsetDateTime requestedAt,
      OffsetDateTime expiresAt) {
    jdbcTemplate.update(
        """
        INSERT INTO ticket_gifts (
          ticket_number, from_user_id, to_user_id, status, requested_at, responded_at,
          expires_at, gifted_at, message, updated_at
        )
        VALUES (
          :ticketNumber, :fromUserId, :toUserId, 'PENDING', :requestedAt, NULL,
          :expiresAt, NULL, :message, :requestedAt
        )
        ON CONFLICT (ticket_number) DO UPDATE
        SET from_user_id = EXCLUDED.from_user_id,
            to_user_id = EXCLUDED.to_user_id,
            status = 'PENDING',
            requested_at = EXCLUDED.requested_at,
            responded_at = NULL,
            expires_at = EXCLUDED.expires_at,
            gifted_at = NULL,
            message = EXCLUDED.message,
            updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("ticketNumber", ticketNumber)
            .addValue("fromUserId", fromUserId)
            .addValue("toUserId", toUserId)
            .addValue("requestedAt", requestedAt)
            .addValue("expiresAt", expiresAt)
            .addValue("message", message));
    return findByTicketNumber(ticketNumber).orElseThrow();
  }

  @Override
  public TicketGiftRecord updateStatus(
      String ticketNumber,
      TicketGiftStatus status,
      OffsetDateTime respondedAt,
      OffsetDateTime giftedAt) {
    jdbcTemplate.update(
        """
        UPDATE ticket_gifts
        SET status = :status,
            responded_at = :respondedAt,
            expires_at = NULL,
            gifted_at = :giftedAt,
            updated_at = :respondedAt
        WHERE ticket_number = :ticketNumber
        """,
        new MapSqlParameterSource()
            .addValue("ticketNumber", ticketNumber)
            .addValue("status", status.name())
            .addValue("respondedAt", respondedAt)
            .addValue("giftedAt", giftedAt));
    return findByTicketNumber(ticketNumber).orElseThrow();
  }

  private Optional<TicketGiftRecord> findOne(String sql, Map<String, ?> parameters) {
    try {
      return Optional.of(jdbcTemplate.queryForObject(sql, parameters, this::mapGift));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  private TicketGiftRecord mapGift(ResultSet rs, int rowNum) throws SQLException {
    return new TicketGiftRecord(
        rs.getString("ticket_number"),
        rs.getLong("from_user_id"),
        rs.getLong("to_user_id"),
        TicketGiftStatus.from(rs.getString("status")),
        rs.getObject("requested_at", OffsetDateTime.class),
        rs.getObject("responded_at", OffsetDateTime.class),
        rs.getObject("expires_at", OffsetDateTime.class),
        rs.getObject("gifted_at", OffsetDateTime.class),
        rs.getString("message"));
  }
}
