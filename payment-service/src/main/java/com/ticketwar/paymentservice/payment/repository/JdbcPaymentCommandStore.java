package com.ticketwar.paymentservice.payment.repository;

import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.dto.PaymentSnapshotUpsertRequestDto;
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
public class JdbcPaymentCommandStore implements PaymentCommandStore {

  private static final String PAYMENT_SELECT =
      """
      SELECT
        p.id AS payment_id,
        p.payment_request_id,
        p.reservation_id,
        p.game_id,
        p.seat_id,
        p.user_id,
        p.amount,
        p.status,
        p.provider_code,
        p.provider_transaction_id,
        p.payment_method_type,
        p.payment_method_label,
        p.receipt_number,
        p.supply_amount,
        p.vat_amount,
        p.cash_receipt_requested,
        p.tax_invoice_requested,
        p.booking_channel,
        p.refundable_until,
        p.settlement_closed,
        p.requested_at,
        p.responded_at
      FROM payments p
      WHERE p.payment_request_id = :paymentRequestId
      """;

  private final NamedParameterJdbcTemplate jdbcTemplate;

  public JdbcPaymentCommandStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Optional<PaymentRecord> findByPaymentRequestId(String paymentRequestId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              PAYMENT_SELECT, Map.of("paymentRequestId", paymentRequestId), this::mapPayment));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public Optional<PaymentRecord> findByPaymentRequestIdForUpdate(String paymentRequestId) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              PAYMENT_SELECT + " FOR UPDATE",
              Map.of("paymentRequestId", paymentRequestId),
              this::mapPayment));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public Optional<PaymentRecord> findByIdempotencyKey(String idempotencyKey) {
    try {
      return Optional.of(
          jdbcTemplate.queryForObject(
              PAYMENT_SELECT.replace(
                  "WHERE p.payment_request_id = :paymentRequestId",
                  "WHERE p.idempotency_key = :idempotencyKey"),
              Map.of("idempotencyKey", idempotencyKey),
              this::mapPayment));
    } catch (EmptyResultDataAccessException exception) {
      return Optional.empty();
    }
  }

  @Override
  public void lockIdempotencyKey(String idempotencyKey) {
    jdbcTemplate.query(
        "SELECT pg_advisory_xact_lock(hashtextextended(:idempotencyKey, 0))",
        Map.of("idempotencyKey", idempotencyKey),
        resultSet -> null);
  }

  @Override
  public List<PaymentRecord> findByPaymentRequestIds(Collection<String> paymentRequestIds) {
    if (paymentRequestIds == null || paymentRequestIds.isEmpty()) {
      return List.of();
    }
    return jdbcTemplate.query(
        PAYMENT_SELECT.replace(
            "WHERE p.payment_request_id = :paymentRequestId",
            "WHERE p.payment_request_id IN (:paymentRequestIds)"),
        Map.of("paymentRequestIds", paymentRequestIds),
        this::mapPayment);
  }

  @Override
  public List<PaymentRecord> findRefundableByUser(Long userId, Long gameId, OffsetDateTime now) {
    String gameFilter = gameId == null ? "" : " AND p.game_id = :gameId";
    MapSqlParameterSource parameters =
        new MapSqlParameterSource().addValue("userId", userId).addValue("now", now);
    if (gameId != null) {
      parameters.addValue("gameId", gameId);
    }
    return jdbcTemplate.query(
        PAYMENT_SELECT.replace(
                "WHERE p.payment_request_id = :paymentRequestId",
                "WHERE p.user_id = :userId"
                    + " AND p.status = 'SUCCESS'"
                    + " AND p.settlement_closed = FALSE"
                    + " AND p.refundable_until > :now"
                    + gameFilter)
            + " ORDER BY p.responded_at DESC, p.id DESC",
        parameters,
        this::mapPayment);
  }

  @Override
  public PaymentRecord upsertSnapshot(
      PaymentSnapshotUpsertRequestDto request, OffsetDateTime syncedAt) {
    jdbcTemplate.update(
        """
        INSERT INTO payments (
          id, payment_request_id, reservation_id, game_id, seat_id, user_id, amount, status,
          fail_reason, provider_code, provider_transaction_id, payment_method_type,
          payment_method_label, receipt_number, supply_amount, vat_amount,
          cash_receipt_requested, tax_invoice_requested, booking_channel, booking_audience_type,
          refundable_until, settlement_closed, requested_at, responded_at, created_at, updated_at
        )
        VALUES (
          :paymentId, :paymentRequestId, :reservationId, :gameId, :seatId, :userId, :amount,
          :status, :failReason, :providerCode, :providerTransactionId, :paymentMethodType,
          :paymentMethodLabel, :receiptNumber, :supplyAmount, :vatAmount,
          :cashReceiptRequested, :taxInvoiceRequested, :bookingChannel, :bookingAudienceType,
          :refundableUntil, :settlementClosed, :requestedAt, :respondedAt, :requestedAt, :syncedAt
        )
        ON CONFLICT (payment_request_id) DO UPDATE SET
          reservation_id = EXCLUDED.reservation_id,
          game_id = EXCLUDED.game_id,
          seat_id = EXCLUDED.seat_id,
          user_id = EXCLUDED.user_id,
          amount = EXCLUDED.amount,
          status = CASE
            WHEN payments.status IN ('SUCCESS', 'FAILED', 'CANCELLED', 'TIMEOUT')
              THEN payments.status
            ELSE EXCLUDED.status
          END,
          fail_reason = COALESCE(payments.fail_reason, EXCLUDED.fail_reason),
          provider_code = COALESCE(payments.provider_code, EXCLUDED.provider_code),
          provider_transaction_id = COALESCE(payments.provider_transaction_id,
            EXCLUDED.provider_transaction_id),
          payment_method_type = COALESCE(payments.payment_method_type,
            EXCLUDED.payment_method_type),
          payment_method_label = COALESCE(payments.payment_method_label,
            EXCLUDED.payment_method_label),
          receipt_number = COALESCE(payments.receipt_number, EXCLUDED.receipt_number),
          supply_amount = COALESCE(payments.supply_amount, EXCLUDED.supply_amount),
          vat_amount = COALESCE(payments.vat_amount, EXCLUDED.vat_amount),
          booking_channel = EXCLUDED.booking_channel,
          booking_audience_type = EXCLUDED.booking_audience_type,
          refundable_until = EXCLUDED.refundable_until,
          settlement_closed = EXCLUDED.settlement_closed,
          updated_at = :syncedAt
        """,
        new MapSqlParameterSource()
            .addValue("paymentId", request.paymentId())
            .addValue("paymentRequestId", request.paymentRequestId())
            .addValue("reservationId", request.reservationId())
            .addValue("gameId", request.gameId())
            .addValue("seatId", request.seatId())
            .addValue("userId", request.userId())
            .addValue("amount", request.amount())
            .addValue("status", PaymentStatus.from(request.status()).name())
            .addValue("failReason", request.failReason())
            .addValue("providerCode", defaultText(request.providerCode(), "TICKET_WAR_SANDBOX"))
            .addValue("providerTransactionId", request.providerTransactionId())
            .addValue("paymentMethodType", defaultText(request.paymentMethodType(), "UNKNOWN"))
            .addValue("paymentMethodLabel", request.paymentMethodLabel())
            .addValue("receiptNumber", request.receiptNumber())
            .addValue("supplyAmount", request.supplyAmount())
            .addValue("vatAmount", request.vatAmount())
            .addValue("cashReceiptRequested", Boolean.TRUE.equals(request.cashReceiptRequested()))
            .addValue("taxInvoiceRequested", Boolean.TRUE.equals(request.taxInvoiceRequested()))
            .addValue("bookingChannel", defaultText(request.bookingChannel(), "ONLINE"))
            .addValue("bookingAudienceType", defaultText(request.bookingAudienceType(), "GENERAL"))
            .addValue("refundableUntil", request.refundableUntil())
            .addValue("settlementClosed", request.settlementClosed())
            .addValue("requestedAt", request.requestedAt())
            .addValue("respondedAt", request.respondedAt())
            .addValue("syncedAt", syncedAt));
    return findByPaymentRequestId(request.paymentRequestId()).orElseThrow();
  }

  @Override
  public PaymentRecord insertEntry(PaymentEntryCreateCommand command) {
    Long paymentId =
        jdbcTemplate.queryForObject(
            """
            INSERT INTO payments (
              payment_request_id, idempotency_key, reservation_id, game_id, seat_id, user_id,
              amount, status, provider_code, payment_method_type, booking_channel,
              booking_audience_type, refundable_until, settlement_closed, requested_at,
              created_at, updated_at
            )
            VALUES (
              :paymentRequestId, :idempotencyKey, :reservationId, :gameId, :seatId, :userId,
              :amount, 'READY', 'TICKET_WAR_SANDBOX', 'UNKNOWN', :bookingChannel,
              :bookingAudienceType, :refundableUntil, :settlementClosed, :requestedAt,
              :requestedAt, :requestedAt
            )
            RETURNING id
            """,
            new MapSqlParameterSource()
                .addValue("paymentRequestId", command.paymentRequestId())
                .addValue("idempotencyKey", command.idempotencyKey())
                .addValue("reservationId", command.reservationId())
                .addValue("gameId", command.gameId())
                .addValue("seatId", command.seatId())
                .addValue("userId", command.userId())
                .addValue("amount", command.amount())
                .addValue("bookingChannel", command.bookingChannel())
                .addValue("bookingAudienceType", command.bookingAudienceType())
                .addValue("refundableUntil", command.refundableUntil())
                .addValue("settlementClosed", command.settlementClosed())
                .addValue("requestedAt", command.requestedAt()),
            Long.class);
    if (paymentId == null) {
      throw new IllegalStateException("Payment entry insert did not return an ID.");
    }
    return findByPaymentRequestId(command.paymentRequestId()).orElseThrow();
  }

  @Override
  public PaymentRecord updatePayment(String paymentRequestId, PaymentUpdateCommand command) {
    String sql =
        """
        UPDATE payments
        SET status = :status,
            responded_at = :respondedAt,
            fail_reason = :reason,
            provider_code = COALESCE(:providerCode, provider_code),
            provider_transaction_id = COALESCE(:providerTransactionId, provider_transaction_id),
            payment_method_type = COALESCE(:paymentMethodType, payment_method_type),
            payment_method_label = COALESCE(:paymentMethodLabel, payment_method_label),
            receipt_number = COALESCE(:receiptNumber, receipt_number),
            supply_amount = COALESCE(:supplyAmount, supply_amount),
            vat_amount = COALESCE(:vatAmount, vat_amount),
            cash_receipt_requested = COALESCE(:cashReceiptRequested, cash_receipt_requested),
            tax_invoice_requested = COALESCE(:taxInvoiceRequested, tax_invoice_requested),
            updated_at = :respondedAt
        WHERE payment_request_id = :paymentRequestId
        """;
    jdbcTemplate.update(
        sql,
        new MapSqlParameterSource()
            .addValue("paymentRequestId", paymentRequestId)
            .addValue("status", command.status().name())
            .addValue("respondedAt", command.respondedAt())
            .addValue("reason", command.reason())
            .addValue("providerCode", command.providerCode())
            .addValue("providerTransactionId", command.providerTransactionId())
            .addValue("paymentMethodType", command.paymentMethodType())
            .addValue("paymentMethodLabel", command.paymentMethodLabel())
            .addValue("receiptNumber", command.receiptNumber())
            .addValue("supplyAmount", command.supplyAmount())
            .addValue("vatAmount", command.vatAmount())
            .addValue("cashReceiptRequested", command.cashReceiptRequested())
            .addValue("taxInvoiceRequested", command.taxInvoiceRequested()));
    return findByPaymentRequestId(paymentRequestId).orElseThrow();
  }

  @Override
  public boolean insertWebhookProcessingEvent(
      String eventId, String paymentRequestId, String eventType, OffsetDateTime receivedAt) {
    int inserted =
        jdbcTemplate.update(
            """
            INSERT INTO payment_service_webhook_events (
              event_id, payment_request_id, event_type, status, received_at, updated_at
            )
            VALUES (:eventId, :paymentRequestId, :eventType, 'PROCESSING', :receivedAt, :receivedAt)
            ON CONFLICT (event_id) DO NOTHING
            """,
            new MapSqlParameterSource()
                .addValue("eventId", eventId)
                .addValue("paymentRequestId", paymentRequestId)
                .addValue("eventType", eventType)
                .addValue("receivedAt", receivedAt));
    return inserted == 1;
  }

  @Override
  public void markWebhookProcessed(
      String eventId, OffsetDateTime processedAt, String ignoredReason) {
    jdbcTemplate.update(
        """
        UPDATE payment_service_webhook_events
        SET status = 'PROCESSED', processed_at = :processedAt, ignored_reason = :ignoredReason,
            last_error = NULL, updated_at = :processedAt
        WHERE event_id = :eventId
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("processedAt", processedAt)
            .addValue("ignoredReason", ignoredReason));
  }

  @Override
  public void markWebhookFailed(String eventId, OffsetDateTime failedAt, String failureReason) {
    jdbcTemplate.update(
        """
        UPDATE payment_service_webhook_events
        SET status = 'FAILED', last_error = :failureReason, updated_at = :failedAt
        WHERE event_id = :eventId
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("failedAt", failedAt)
            .addValue("failureReason", truncate(failureReason, 500)));
  }

  @Override
  public void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      String paymentRequestId,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt) {
    jdbcTemplate.update(
        """
        INSERT INTO payment_domain_event_outbox (
          event_id, event_type, event_version, payment_request_id, dedupe_key, payload_json,
          status, attempt_count, next_retry_at, created_at, updated_at
        )
        VALUES (
          :eventId, :eventType, :eventVersion, :paymentRequestId, :dedupeKey, :payloadJson,
          'PENDING', 0, :createdAt, :createdAt, :createdAt
        )
        ON CONFLICT (dedupe_key) DO NOTHING
        """,
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("eventType", eventType)
            .addValue("eventVersion", eventVersion)
            .addValue("paymentRequestId", paymentRequestId)
            .addValue("dedupeKey", dedupeKey)
            .addValue("payloadJson", payloadJson)
            .addValue("createdAt", createdAt));
  }

  private PaymentRecord mapPayment(ResultSet rs, int rowNum) throws SQLException {
    return new PaymentRecord(
        rs.getLong("payment_id"),
        rs.getString("payment_request_id"),
        rs.getLong("reservation_id"),
        rs.getLong("game_id"),
        rs.getLong("seat_id"),
        rs.getLong("user_id"),
        rs.getInt("amount"),
        PaymentStatus.from(rs.getString("status")),
        rs.getString("provider_code"),
        rs.getString("provider_transaction_id"),
        rs.getString("payment_method_type"),
        rs.getString("payment_method_label"),
        rs.getString("receipt_number"),
        nullableInteger(rs, "supply_amount"),
        nullableInteger(rs, "vat_amount"),
        nullableBoolean(rs, "cash_receipt_requested"),
        nullableBoolean(rs, "tax_invoice_requested"),
        rs.getString("booking_channel"),
        rs.getObject("refundable_until", OffsetDateTime.class),
        rs.getBoolean("settlement_closed"),
        rs.getObject("requested_at", OffsetDateTime.class),
        rs.getObject("responded_at", OffsetDateTime.class));
  }

  private Integer nullableInteger(ResultSet rs, String column) throws SQLException {
    int value = rs.getInt(column);
    return rs.wasNull() ? null : value;
  }

  private Boolean nullableBoolean(ResultSet rs, String column) throws SQLException {
    boolean value = rs.getBoolean(column);
    return rs.wasNull() ? null : value;
  }

  private String truncate(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    return value.length() <= maxLength ? value : value.substring(0, maxLength);
  }

  private String defaultText(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }
}
