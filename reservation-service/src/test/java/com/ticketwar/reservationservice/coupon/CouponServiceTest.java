package com.ticketwar.reservationservice.coupon;

import static org.assertj.core.api.Assertions.*;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;

class CouponServiceTest {
  private JdbcTemplate jdbc;
  private CouponService service;
  private TransactionTemplate tx;
  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-10-19T03:00:00Z");

  @BeforeEach
  void setup() throws Exception {
    var ds =
        new SingleConnectionDataSource(
            "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
            "sa",
            "",
            true);
    jdbc = new JdbcTemplate(ds);
    tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    var resource = new ClassPathResource("db/migration/V5__add_coupon_wallet.sql");
    String sql =
        new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
            .replace("TIMESTAMPTZ", "TIMESTAMP WITH TIME ZONE");
    for (String statement : sql.split(";")) if (!statement.isBlank()) jdbc.execute(statement);
    jdbc.execute(
        "CREATE TABLE reservations(id BIGINT PRIMARY KEY,user_id BIGINT,game_id BIGINT,status VARCHAR(30),hold_expires_at TIMESTAMP WITH TIME ZONE,price_snapshot INTEGER,base_price_snapshot INTEGER,discount_amount_snapshot INTEGER,promotion_discount_amount_snapshot INTEGER,promotion_code VARCHAR(60),ticket_type VARCHAR(30),delivery_method VARCHAR(30),updated_at TIMESTAMP WITH TIME ZONE)");
    service =
        new CouponService(
            new NamedParameterJdbcTemplate(ds), Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
    jdbc.update(
        "INSERT INTO reservations(id,user_id,game_id,status,hold_expires_at,price_snapshot,base_price_snapshot,ticket_type,delivery_method) VALUES (1,10,7,'HOLDING',?,12000,12000,'ADULT','MOBILE_QR'),(2,10,7,'HOLDING',?,12000,12000,'ADULT','MOBILE_QR')",
        NOW.plusMinutes(8),
        NOW.plusMinutes(8));
  }

  private CouponService.CampaignInput input(String code, String usage) {
    return new CouponService.CampaignInput(
        code, "테스트 쿠폰", usage, "FIXED_AMOUNT", 3000, null, null, null, NOW.plusDays(1), true);
  }

  private ReservationRecord hold(long id) {
    return new ReservationRecord(
        id,
        10L,
        7L,
        100L + id,
        ReservationStatus.HOLDING,
        "HELD",
        NOW.plusMinutes(8),
        null,
        null,
        null,
        "ONLINE",
        "GENERAL",
        12000,
        "ADULT",
        "MOBILE_QR");
  }

  @Test
  void registrationExplainsInvalidExpiredInactiveAndConsumedCodes() {
    tx.executeWithoutResult(
        s -> {
          assertThatThrownBy(() -> service.register(10L, "없는번호"))
              .isInstanceOfSatisfying(
                  CouponRegistrationException.class,
                  e -> assertThat(e.code()).isEqualTo("COUPON_INVALID_CODE"));
          service.save(null, input("STATUS", "PUBLIC_ONCE_PER_USER"));
          service.register(10L, "STATUS");
          service.price(10L, List.of(hold(1)), "ADULT", "STATUS", "MOBILE_QR", true);
          assertThatThrownBy(() -> service.register(10L, "STATUS"))
              .isInstanceOfSatisfying(
                  CouponRegistrationException.class,
                  e -> assertThat(e.code()).isEqualTo("COUPON_RESERVED"));
          jdbc.update("UPDATE reservations SET status='CONFIRMED' WHERE id=1");
          assertThatThrownBy(() -> service.register(10L, "STATUS"))
              .isInstanceOfSatisfying(
                  CouponRegistrationException.class,
                  e -> assertThat(e.code()).isEqualTo("COUPON_ALREADY_USED"));
          jdbc.update("UPDATE reservations SET status='CANCELLED' WHERE id=1");
          service.register(10L, "STATUS");
          jdbc.update("UPDATE reservation_coupons SET active=false");
          assertThatThrownBy(() -> service.register(10L, "STATUS"))
              .isInstanceOfSatisfying(
                  CouponRegistrationException.class,
                  e -> assertThat(e.code()).isEqualTo("COUPON_INACTIVE"));
          jdbc.update("UPDATE reservation_coupons SET active=true");
          jdbc.update("UPDATE reservation_coupon_wallet SET expires_at=?", NOW.minusMinutes(1));
          assertThatThrownBy(() -> service.register(10L, "STATUS"))
              .isInstanceOfSatisfying(
                  CouponRegistrationException.class,
                  e -> assertThat(e.code()).isEqualTo("COUPON_EXPIRED"));
        });
  }

  @Test
  void registrationIsNotConsumptionAndDiscountIsOncePerOrder() {
    tx.executeWithoutResult(
        s -> {
          service.save(null, input("WELCOME", "PUBLIC_ONCE_PER_USER"));
          service.register(10L, "welcome");
          assertThat(service.wallet(10L).getFirst().status()).isEqualTo("AVAILABLE");
          var result =
              service.price(10L, List.of(hold(1), hold(2)), "ADULT", "WELCOME", "MOBILE_QR", true);
          assertThat(result.totalAmount()).isEqualTo(21000);
          assertThat(
                  result.items().stream().mapToInt(CouponService.PriceItem::couponDiscount).sum())
              .isEqualTo(3000);
          assertThat(service.wallet(10L).getFirst().status()).isEqualTo("RESERVED");
          assertThatThrownBy(
                  () ->
                      service.price(10L, List.of(hold(99)), "ADULT", "WELCOME", "MOBILE_QR", false))
              .hasMessageContaining("already used");
        });
  }

  @Test
  void cancellationRestoresOnlyAfterEverySeatIsCancelledAndNeverExtendsExpiry() {
    tx.executeWithoutResult(
        s -> {
          service.save(null, input("RESTORE", "PUBLIC_ONCE_PER_USER"));
          service.register(10L, "RESTORE");
          service.price(10L, List.of(hold(1), hold(2)), "ADULT", "RESTORE", "MOBILE_QR", true);
          jdbc.update("UPDATE reservations SET status='CONFIRMED'");
          assertThat(service.wallet(10L).getFirst().status()).isEqualTo("USED");
          jdbc.update("UPDATE reservations SET status='CANCELLED' WHERE id=1");
          assertThat(service.wallet(10L).getFirst().status()).isEqualTo("USED");
          jdbc.update("UPDATE reservations SET status='CANCELLED' WHERE id=2");
          assertThat(service.wallet(10L).getFirst().status()).isEqualTo("AVAILABLE");
          assertThat(service.wallet(10L).getFirst().expiresAt().toInstant())
              .isEqualTo(NOW.plusDays(1).toInstant());
          jdbc.update("UPDATE reservation_coupon_wallet SET expires_at=?", NOW.minusMinutes(1));
          assertThat(service.wallet(10L).getFirst().status()).isEqualTo("EXPIRED");
          assertThatThrownBy(
                  () ->
                      service.price(10L, List.of(hold(1)), "ADULT", "RESTORE", "MOBILE_QR", false))
              .hasMessageContaining("expired");
        });
  }

  @Test
  void uniqueCodeCannotBeRegisteredByAnotherAccountAndRepeatableCodesAllowReuse() {
    tx.executeWithoutResult(
        s -> {
          var unique = service.save(null, input("", "UNIQUE_ONCE"));
          assertThat(unique.code()).hasSize(24);
          service.register(10L, unique.code());
          assertThatThrownBy(() -> service.register(11L, unique.code()))
              .hasMessageContaining("already been registered");
          service.save(null, input("REPEAT", "PUBLIC_REPEATABLE"));
          service.register(10L, "REPEAT");
          service.price(10L, List.of(hold(1)), "ADULT", "REPEAT", "MOBILE_QR", true);
          assertThat(
                  service.wallet(10L).stream()
                      .filter(c -> c.coupon().code().equals("REPEAT"))
                      .findFirst()
                      .orElseThrow()
                      .status())
              .isEqualTo("AVAILABLE");
        });
  }

  @Test
  void policiesRequireProofAndCouponScopeIsValidated() {
    tx.executeWithoutResult(
        s -> {
          service.savePolicy(new CouponService.DiscountPolicy("DISABLED", 50, true));
          assertThatThrownBy(
                  () -> service.price(10L, List.of(hold(1)), "DISABLED", null, "MOBILE_QR", false))
              .hasMessageContaining("proof");
          assertThat(
                  service
                      .price(10L, List.of(hold(1)), "DISABLED", null, "PAPER_PICKUP", false)
                      .totalAmount())
              .isEqualTo(6000);
          service.save(
              null,
              new CouponService.CampaignInput(
                  "OTHER",
                  "Other game",
                  "PUBLIC_ONCE_PER_USER",
                  "PERCENT",
                  10,
                  99L,
                  null,
                  null,
                  NOW.plusDays(1),
                  true));
          service.register(10L, "OTHER");
          assertThatThrownBy(
                  () -> service.price(10L, List.of(hold(1)), "ADULT", "OTHER", "MOBILE_QR", false))
              .hasMessageContaining("this game");
        });
  }
}
