package com.ticketwar.paymentservice.payment.checkout;

import java.time.OffsetDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class PaymentCheckoutSessionStore {
  private final NamedParameterJdbcTemplate jdbcTemplate;

  public PaymentCheckoutSessionStore(NamedParameterJdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public void register(PaymentCheckoutTokenPayload payload, OffsetDateTime expiresAt) {
    jdbcTemplate.update(
        """
        INSERT INTO payment_checkout_sessions
          (jti, user_id, game_id, payment_request_ids, status, expires_at)
        VALUES (:jti, :userId, :gameId, :paymentIds, 'ACTIVE', :expiresAt)
        ON CONFLICT (jti) DO NOTHING
        """,
        new MapSqlParameterSource()
            .addValue("jti", payload.jti())
            .addValue("userId", payload.userId())
            .addValue("gameId", payload.gameId())
            .addValue("paymentIds", String.join(",", payload.paymentRequestIds()))
            .addValue("expiresAt", expiresAt));
  }

  public void consume(PaymentCheckoutTokenPayload payload, OffsetDateTime now) {
    int updated =
        jdbcTemplate.update(
            """
            UPDATE payment_checkout_sessions
            SET status = 'CONSUMED', consumed_at = :now
            WHERE jti = :jti AND user_id = :userId AND game_id = :gameId
              AND status = 'ACTIVE' AND expires_at > :now
            """,
            new MapSqlParameterSource()
                .addValue("jti", payload.jti())
                .addValue("userId", payload.userId())
                .addValue("gameId", payload.gameId())
                .addValue("now", now));
    if (updated != 1) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Checkout session already consumed or expired.");
    }
  }

  public void invalidateVerifiedOrder(String jti, OffsetDateTime now) {
    jdbcTemplate.update(
        "UPDATE payment_checkout_sessions SET status='CONSUMED',consumed_at=:now WHERE jti=:jti AND status='ACTIVE'",
        java.util.Map.of("jti", jti, "now", now));
  }
}
