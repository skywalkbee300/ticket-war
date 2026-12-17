package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.domain.SeatStatus;
import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotUpsertRequestDto;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcReservationCommandStore implements ReservationCommandStore {

  @Override
  public Map<String, Object> findTicketDisplaySnapshot(Long seatId) {
    return jdbcTemplate
        .query(
            "SELECT * FROM reservation_seat_identity WHERE seat_id=:seat",
            Map.of("seat", seatId),
            (rs, row) -> {
              var snapshot = new java.util.HashMap<String, Object>();
              snapshot.put("stadiumName", rs.getString("stadium_name"));
              snapshot.put("homeTeam", rs.getString("home_team"));
              snapshot.put("awayTeam", rs.getString("away_team"));
              snapshot.put("startsAt", rs.getObject("starts_at", OffsetDateTime.class).toString());
              snapshot.put("gameStatus", rs.getString("game_status"));
              snapshot.put("gameStatusReason", rs.getString("game_status_reason"));
              snapshot.put("section", rs.getString("section"));
              snapshot.put("rowLabel", rs.getString("row_label"));
              snapshot.put("seatNumber", rs.getInt("seat_number"));
              return snapshot;
            })
        .stream()
        .findFirst()
        .orElseGet(java.util.HashMap::new);
  }

  private static final String RESERVATION_SELECT_BASE =
      """
      SELECT
        r.id AS reservation_id,
        r.user_id,
        r.game_id,
        r.seat_id,
        r.status,
        inventory.status AS seat_status,
        r.hold_expires_at,
        r.confirmed_at,
        r.cancelled_at,
        r.failure_reason,
        r.booking_channel,
        r.booking_audience_type,
        r.price_snapshot,
        r.base_price_snapshot,
        r.discount_amount_snapshot,
        r.pricing_policy_name,
        r.promotion_code,
        r.promotion_discount_amount_snapshot,
        r.ticket_type,
        r.delivery_method
      FROM reservations r
      JOIN reservation_seat_inventory inventory ON inventory.seat_id = r.seat_id
      """;

  private static final String RESERVATION_SELECT =
      RESERVATION_SELECT_BASE + " WHERE r.id = :reservationId";

  private static final String SEAT_CATALOG_SELECT =
      """
      SELECT seat_id, game_id, status, price, booking_open_at, booking_close_at
      FROM reservation_seat_catalog
      WHERE game_id = :gameId AND seat_id IN (:seatIds)
      ORDER BY seat_id
      FOR UPDATE
      """;

  private final NamedParameterJdbcTemplate jdbcTemplate;

  public JdbcReservationCommandStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Optional<ReservationRecord> findById(Long reservationId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              RESERVATION_SELECT, Map.of("reservationId", reservationId), this::mapReservation));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public Optional<ReservationRecord> findByIdForUpdate(Long reservationId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              RESERVATION_SELECT + " FOR UPDATE",
              Map.of("reservationId", reservationId),
              this::mapReservation));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public Optional<ReservationGamePaymentPolicy> findGamePaymentPolicy(Long gameId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              """
              SELECT game_id, starts_at, cancellation_deadline_minutes_before_game, settlement_closed
              FROM reservation_game_payment_policies
              WHERE game_id = :gameId
              """,
              Map.of("gameId", gameId),
              (rs, rowNum) ->
                  new ReservationGamePaymentPolicy(
                      rs.getLong("game_id"),
                      rs.getObject("starts_at", OffsetDateTime.class),
                      rs.getLong("cancellation_deadline_minutes_before_game"),
                      rs.getBoolean("settlement_closed"))));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public Optional<ReservationRecord> findActiveBySeatForUpdate(Long seatId, OffsetDateTime now) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              RESERVATION_SELECT_BASE
                  + " WHERE r.seat_id = :seatId"
                  + " AND r.status IN ('HOLDING', 'PAYMENT_PENDING')"
                  + " AND (r.hold_expires_at IS NULL OR r.hold_expires_at > :now)"
                  + " ORDER BY r.id DESC LIMIT 1 FOR UPDATE",
              new MapSqlParameterSource().addValue("seatId", seatId).addValue("now", now),
              this::mapReservation));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public List<SeatCatalogRecord> findSeatCatalogForUpdate(Long gameId, List<Long> seatIds) {
    return jdbcTemplate.query(
        SEAT_CATALOG_SELECT,
        new MapSqlParameterSource().addValue("gameId", gameId).addValue("seatIds", seatIds),
        (rs, rowNum) ->
            new SeatCatalogRecord(
                rs.getLong("seat_id"),
                rs.getLong("game_id"),
                SeatStatus.from(rs.getString("status")),
                rs.getInt("price"),
                rs.getObject("booking_open_at", OffsetDateTime.class),
                rs.getObject("booking_close_at", OffsetDateTime.class)));
  }

  @Override
  public ReservationRecord insertHold(
      Long userId,
      Long gameId,
      Long seatId,
      OffsetDateTime holdExpiresAt,
      Integer priceSnapshot,
      String ticketType,
      String promotionCode,
      String deliveryMethod,
      OffsetDateTime createdAt) {
    Long reservationId =
        jdbcTemplate.queryForObject(
            """
            INSERT INTO reservations (
              user_id, game_id, seat_id, status, hold_expires_at, booking_channel,
              booking_audience_type, price_snapshot, base_price_snapshot,
              discount_amount_snapshot, pricing_policy_name, promotion_code,
              promotion_discount_amount_snapshot, ticket_type, delivery_method,
              created_at, updated_at
            ) VALUES (
              :userId, :gameId, :seatId, 'HOLDING', :holdExpiresAt, 'ONLINE',
              'GENERAL', :priceSnapshot, :priceSnapshot, 0, NULL, :promotionCode, 0,
              :ticketType, :deliveryMethod,
              :createdAt, :createdAt
            ) RETURNING id
            """,
            new MapSqlParameterSource()
                .addValue("userId", userId)
                .addValue("gameId", gameId)
                .addValue("seatId", seatId)
                .addValue("holdExpiresAt", holdExpiresAt)
                .addValue("priceSnapshot", priceSnapshot)
                .addValue("promotionCode", promotionCode)
                .addValue("ticketType", defaultText(ticketType, "ADULT"))
                .addValue("deliveryMethod", defaultText(deliveryMethod, "MOBILE_QR"))
                .addValue("createdAt", createdAt),
            (rs, rowNum) -> rs.getLong(1));
    jdbcTemplate.update(
        "UPDATE reservation_seat_catalog SET status = 'HELD', updated_at = :updatedAt WHERE seat_id = :seatId",
        new MapSqlParameterSource().addValue("seatId", seatId).addValue("updatedAt", createdAt));
    jdbcTemplate.update(
        "INSERT INTO reservation_seat_inventory (seat_id, status, updated_at) VALUES (:seatId, 'HELD', :updatedAt) ON CONFLICT (seat_id) DO UPDATE SET status = 'HELD', updated_at = :updatedAt",
        new MapSqlParameterSource().addValue("seatId", seatId).addValue("updatedAt", createdAt));
    return findById(reservationId).orElseThrow();
  }

  @Override
  public long countActiveHoldsByUserId(Long userId, OffsetDateTime now) {
    Long count =
        jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*) FROM reservations
            WHERE user_id = :userId AND status IN ('HOLDING', 'PAYMENT_PENDING')
              AND (hold_expires_at IS NULL OR hold_expires_at > :now)
            """,
            new MapSqlParameterSource().addValue("userId", userId).addValue("now", now),
            Long.class);
    return count == null ? 0 : count;
  }

  @Override
  public List<Long> findExpiredHoldIds(OffsetDateTime now, int limit) {
    return jdbcTemplate.queryForList(
        """
        SELECT id
        FROM reservations
        WHERE status IN ('HOLDING', 'PAYMENT_PENDING')
          AND hold_expires_at IS NOT NULL
          AND hold_expires_at <= :now
        ORDER BY hold_expires_at, id
        LIMIT :limit
        FOR UPDATE SKIP LOCKED
        """,
        new MapSqlParameterSource().addValue("now", now).addValue("limit", limit),
        Long.class);
  }

  @Override
  public void updateCheckoutOptions(
      Long reservationId, String ticketType, String deliveryMethod, OffsetDateTime updatedAt) {
    jdbcTemplate.update(
        """
        UPDATE reservations SET ticket_type = :ticketType, delivery_method = :deliveryMethod, updated_at = :updatedAt
        WHERE id = :reservationId AND status IN ('HOLDING', 'PAYMENT_PENDING')
        """,
        new MapSqlParameterSource()
            .addValue("reservationId", reservationId)
            .addValue("ticketType", ticketType)
            .addValue("deliveryMethod", deliveryMethod)
            .addValue("updatedAt", updatedAt));
  }

  @Override
  public ReservationRecord upsertSnapshot(
      ReservationSnapshotUpsertRequestDto request, OffsetDateTime syncedAt) {
    jdbcTemplate.update(
        """
        INSERT INTO reservation_seat_catalog (seat_id, game_id, status, price, updated_at)
        VALUES (:seatId, :gameId, :seatStatus, COALESCE(:priceSnapshot, 0), :syncedAt)
        ON CONFLICT (seat_id) DO UPDATE SET
          game_id = EXCLUDED.game_id,
          status = CASE
            WHEN reservation_seat_catalog.status IN ('HELD', 'BOOKED')
              AND EXCLUDED.status = 'AVAILABLE'
              THEN reservation_seat_catalog.status
            ELSE EXCLUDED.status
          END,
          price = CASE
            WHEN :priceSnapshot IS NULL THEN reservation_seat_catalog.price
            ELSE EXCLUDED.price
          END,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("seatId", request.seatId())
            .addValue("gameId", request.gameId())
            .addValue("seatStatus", SeatStatus.from(request.seatStatus()).name())
            .addValue("priceSnapshot", request.priceSnapshot())
            .addValue("syncedAt", syncedAt));
    jdbcTemplate.update(
        """
        INSERT INTO reservation_seat_inventory (seat_id, status, updated_at)
        VALUES (:seatId, :seatStatus, :syncedAt)
        ON CONFLICT (seat_id) DO UPDATE SET
          status = CASE
            WHEN EXISTS (
              SELECT 1 FROM reservations
              WHERE id = :reservationId
                AND status IN ('CONFIRMED', 'FAILED', 'CANCELLED', 'EXPIRED')
            ) THEN reservation_seat_inventory.status
            ELSE EXCLUDED.status
          END,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("seatId", request.seatId())
            .addValue("reservationId", request.reservationId())
            .addValue("seatStatus", SeatStatus.from(request.seatStatus()).name())
            .addValue("syncedAt", syncedAt));
    jdbcTemplate.update(
        """
        INSERT INTO reservations (
          id, user_id, game_id, seat_id, status, hold_expires_at, confirmed_at,
          cancelled_at, failure_reason, booking_channel, booking_audience_type,
          price_snapshot, base_price_snapshot, discount_amount_snapshot, pricing_policy_name,
          promotion_code, promotion_discount_amount_snapshot, ticket_type, delivery_method,
          created_at, updated_at
        )
        VALUES (
          :reservationId, :userId, :gameId, :seatId, :status, :holdExpiresAt, :confirmedAt,
          :cancelledAt, :failureReason, :bookingChannel, :bookingAudienceType,
          :priceSnapshot, :basePriceSnapshot, :discountAmountSnapshot, :pricingPolicyName,
          :promotionCode, :promotionDiscountAmountSnapshot, :ticketType, :deliveryMethod,
          :syncedAt, :syncedAt
        )
        ON CONFLICT (id) DO UPDATE SET
          user_id = EXCLUDED.user_id,
          game_id = EXCLUDED.game_id,
          seat_id = EXCLUDED.seat_id,
          status = CASE
            WHEN reservations.status IN ('CONFIRMED', 'FAILED', 'CANCELLED', 'EXPIRED')
              THEN reservations.status
            ELSE EXCLUDED.status
          END,
          hold_expires_at = CASE
            WHEN reservations.status IN ('CONFIRMED', 'FAILED', 'CANCELLED', 'EXPIRED')
              THEN reservations.hold_expires_at
            ELSE EXCLUDED.hold_expires_at
          END,
          booking_channel = EXCLUDED.booking_channel,
          booking_audience_type = EXCLUDED.booking_audience_type,
          price_snapshot = EXCLUDED.price_snapshot,
          base_price_snapshot = EXCLUDED.base_price_snapshot,
          discount_amount_snapshot = EXCLUDED.discount_amount_snapshot,
          pricing_policy_name = EXCLUDED.pricing_policy_name,
          promotion_code = EXCLUDED.promotion_code,
          promotion_discount_amount_snapshot = EXCLUDED.promotion_discount_amount_snapshot,
          ticket_type = EXCLUDED.ticket_type,
          delivery_method = EXCLUDED.delivery_method,
          updated_at = EXCLUDED.updated_at
        """,
        new MapSqlParameterSource()
            .addValue("reservationId", request.reservationId())
            .addValue("userId", request.userId())
            .addValue("gameId", request.gameId())
            .addValue("seatId", request.seatId())
            .addValue("status", ReservationStatus.from(request.status()).name())
            .addValue("holdExpiresAt", request.holdExpiresAt())
            .addValue("confirmedAt", request.confirmedAt())
            .addValue("cancelledAt", request.cancelledAt())
            .addValue("failureReason", request.failureReason())
            .addValue("bookingChannel", defaultText(request.bookingChannel(), "ONLINE"))
            .addValue("bookingAudienceType", defaultText(request.bookingAudienceType(), "GENERAL"))
            .addValue("priceSnapshot", request.priceSnapshot())
            .addValue(
                "basePriceSnapshot",
                defaultInteger(request.basePriceSnapshot(), request.priceSnapshot()))
            .addValue("discountAmountSnapshot", defaultInteger(request.discountAmountSnapshot(), 0))
            .addValue("pricingPolicyName", request.pricingPolicyName())
            .addValue("promotionCode", request.promotionCode())
            .addValue(
                "promotionDiscountAmountSnapshot",
                defaultInteger(request.promotionDiscountAmountSnapshot(), 0))
            .addValue("ticketType", defaultText(request.ticketType(), "ADULT"))
            .addValue("deliveryMethod", defaultText(request.deliveryMethod(), "MOBILE_QR"))
            .addValue("syncedAt", syncedAt));
    return findById(request.reservationId()).orElseThrow();
  }

  @Override
  public ReservationRecord updateReservation(Long reservationId, ReservationUpdateCommand command) {
    jdbcTemplate.update(
        """
        UPDATE reservations
        SET status = :status,
            hold_expires_at = :holdExpiresAt,
            confirmed_at = :confirmedAt,
            cancelled_at = :cancelledAt,
            failure_reason = :failureReason,
            updated_at = :updatedAt
        WHERE id = :reservationId
        """,
        new MapSqlParameterSource()
            .addValue("reservationId", reservationId)
            .addValue("status", command.status().name())
            .addValue("holdExpiresAt", command.holdExpiresAt())
            .addValue("confirmedAt", command.confirmedAt())
            .addValue("cancelledAt", command.cancelledAt())
            .addValue("failureReason", command.failureReason())
            .addValue("updatedAt", command.updatedAt()));
    jdbcTemplate.update(
        "UPDATE reservation_seat_catalog SET status = :seatStatus, updated_at = :updatedAt WHERE seat_id = (SELECT seat_id FROM reservations WHERE id = :reservationId)",
        new MapSqlParameterSource()
            .addValue("reservationId", reservationId)
            .addValue("seatStatus", command.seatStatus())
            .addValue("updatedAt", command.updatedAt()));
    jdbcTemplate.update(
        """
        UPDATE reservation_seat_inventory
        SET status = :seatStatus, updated_at = :updatedAt
        WHERE seat_id = (SELECT seat_id FROM reservations WHERE id = :reservationId)
        """,
        new MapSqlParameterSource()
            .addValue("reservationId", reservationId)
            .addValue("seatStatus", command.seatStatus())
            .addValue("updatedAt", command.updatedAt()));
    return findById(reservationId).orElseThrow();
  }

  @Override
  public void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      Long reservationId,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt) {
    jdbcTemplate.update(
        """
        INSERT INTO reservation_domain_event_outbox (
          event_id, event_type, event_version, reservation_id, dedupe_key, payload_json,
          status, attempt_count, next_retry_at, created_at, updated_at
        )
        VALUES (
          :eventId, :eventType, :eventVersion, :reservationId, :dedupeKey, :payloadJson,
          'PENDING', 0, :createdAt, :createdAt, :createdAt
        )
        ON CONFLICT (dedupe_key) DO NOTHING
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("eventType", eventType)
            .addValue("eventVersion", eventVersion)
            .addValue("reservationId", reservationId)
            .addValue("dedupeKey", dedupeKey)
            .addValue("payloadJson", payloadJson)
            .addValue("createdAt", createdAt));
  }

  private ReservationRecord mapReservation(ResultSet rs, int rowNum) throws SQLException {
    return new ReservationRecord(
        rs.getLong("reservation_id"),
        rs.getLong("user_id"),
        rs.getLong("game_id"),
        rs.getLong("seat_id"),
        ReservationStatus.from(rs.getString("status")),
        rs.getString("seat_status"),
        rs.getObject("hold_expires_at", OffsetDateTime.class),
        rs.getObject("confirmed_at", OffsetDateTime.class),
        rs.getObject("cancelled_at", OffsetDateTime.class),
        rs.getString("failure_reason"),
        rs.getString("booking_channel"),
        rs.getString("booking_audience_type"),
        nullableInteger(rs, "price_snapshot"),
        nullableInteger(rs, "base_price_snapshot"),
        nullableInteger(rs, "discount_amount_snapshot"),
        rs.getString("pricing_policy_name"),
        rs.getString("promotion_code"),
        nullableInteger(rs, "promotion_discount_amount_snapshot"),
        rs.getString("ticket_type"),
        rs.getString("delivery_method"));
  }

  private Integer nullableInteger(ResultSet rs, String column) throws SQLException {
    int value = rs.getInt(column);
    return rs.wasNull() ? null : value;
  }

  private String defaultText(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  private Integer defaultInteger(Integer value, Integer fallback) {
    return value == null ? fallback : value;
  }
}
