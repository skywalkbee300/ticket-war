package com.ticketwar.paymentservice.payment.toss;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TossOrderStore {
  private final NamedParameterJdbcTemplate jdbc;

  public TossOrderStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public void register(Order order, OffsetDateTime now) {
    jdbc.update(
        """
        INSERT INTO toss_checkout_orders
          (order_id,checkout_jti,user_id,game_id,total_amount,payment_request_ids,created_at,updated_at)
        VALUES (:id,:jti,:user,:game,:amount,:ids,:now,:now)
        ON CONFLICT (order_id) DO NOTHING
        """,
        Map.of(
            "id",
            order.orderId(),
            "jti",
            order.jti(),
            "user",
            order.userId(),
            "game",
            order.gameId(),
            "amount",
            order.amount(),
            "ids",
            String.join(",", order.paymentIds()),
            "now",
            now));
    for (String id : order.paymentIds()) {
      jdbc.update(
          "INSERT INTO toss_checkout_order_items (payment_request_id,reservation_id,order_id) SELECT payment_request_id,reservation_id,:order FROM payments WHERE payment_request_id=:id ON CONFLICT DO NOTHING",
          Map.of("id", id, "order", order.orderId()));
      String registered =
          jdbc
              .query(
                  "SELECT order_id FROM toss_checkout_order_items WHERE payment_request_id=:id",
                  Map.of("id", id),
                  (rs, row) -> rs.getString(1))
              .stream()
              .findFirst()
              .orElse(null);
      if (!order.orderId().equals(registered)) {
        throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT,
            "Payment already belongs to another Toss checkout.");
      }
    }
  }

  public void lockPayments(List<String> ids) {
    jdbc.query(
        "SELECT payment_request_id FROM payments WHERE payment_request_id IN (:ids) ORDER BY payment_request_id FOR UPDATE",
        Map.of("ids", ids),
        (rs, row) -> rs.getString(1));
  }

  public Optional<Order> find(String orderId, boolean lock) {
    return jdbc
        .query(
            "SELECT * FROM toss_checkout_orders WHERE order_id=:id" + (lock ? " FOR UPDATE" : ""),
            Map.of("id", orderId),
            (rs, row) ->
                new Order(
                    rs.getString("order_id"),
                    rs.getString("checkout_jti"),
                    rs.getLong("user_id"),
                    rs.getLong("game_id"),
                    rs.getInt("total_amount"),
                    Arrays.asList(rs.getString("payment_request_ids").split(",")),
                    rs.getString("payment_key"),
                    rs.getString("status")))
        .stream()
        .findFirst();
  }

  public Optional<String> orderIdForPayment(String paymentId) {
    return jdbc
        .query(
            "SELECT order_id FROM toss_checkout_order_items WHERE payment_request_id=:id",
            Map.of("id", paymentId),
            (rs, row) -> rs.getString(1))
        .stream()
        .findFirst();
  }

  public void mark(String id, String paymentKey, String status, OffsetDateTime now) {
    jdbc.update(
        "UPDATE toss_checkout_orders SET payment_key=:key,status=:status,updated_at=:now WHERE order_id=:id",
        Map.of("key", paymentKey, "status", status, "now", now, "id", id));
  }

  public record Order(
      String orderId,
      String jti,
      Long userId,
      Long gameId,
      int amount,
      List<String> paymentIds,
      String paymentKey,
      String status) {}
}
