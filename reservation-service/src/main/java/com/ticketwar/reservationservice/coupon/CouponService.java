package com.ticketwar.reservationservice.coupon;

import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CouponService {
  private final NamedParameterJdbcTemplate jdbc;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public CouponService(NamedParameterJdbcTemplate jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  public record Campaign(
      Long id,
      String code,
      String name,
      String usagePolicy,
      String discountType,
      int discountValue,
      Long gameId,
      String ticketType,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      boolean active) {}

  public record CampaignInput(
      String code,
      String name,
      String usagePolicy,
      String discountType,
      int discountValue,
      Long gameId,
      String ticketType,
      OffsetDateTime startsAt,
      OffsetDateTime endsAt,
      boolean active) {}

  public record WalletItem(Campaign coupon, String status, OffsetDateTime expiresAt) {}

  public record DiscountPolicy(String ticketType, int percent, boolean requiresProof) {}

  public record PriceItem(
      Long reservationId, int baseAmount, int discountAmount, int couponDiscount, int amount) {}

  public record Quote(
      List<PriceItem> items, int totalAmount, int discountAmount, boolean requiresProof) {}

  private Campaign row(java.sql.ResultSet rs, int index) throws java.sql.SQLException {
    return new Campaign(
        rs.getLong("id"),
        rs.getString("code"),
        rs.getString("name"),
        rs.getString("usage_policy"),
        rs.getString("discount_type"),
        rs.getInt("discount_value"),
        rs.getObject("game_id", Long.class),
        rs.getString("ticket_type"),
        rs.getObject("starts_at", OffsetDateTime.class),
        rs.getObject("ends_at", OffsetDateTime.class),
        rs.getBoolean("active"));
  }

  @Transactional(readOnly = true)
  public List<Campaign> campaigns() {
    return jdbc.query("SELECT * FROM reservation_coupons ORDER BY id DESC", Map.of(), this::row);
  }

  @Transactional
  public Campaign save(Long id, CampaignInput input) {
    var now = OffsetDateTime.now(clock);
    String code = normalize(input.code());
    if (code.isEmpty() && "UNIQUE_ONCE".equals(input.usagePolicy())) {
      byte[] bytes = new byte[12];
      random.nextBytes(bytes);
      code = java.util.HexFormat.of().withUpperCase().formatHex(bytes);
    }
    require(
        code.matches("[A-Z0-9_-]{3,60}"),
        "Coupon code must contain 3-60 letters, numbers, hyphens or underscores.");
    require(
        input.name() != null && !input.name().isBlank() && input.name().length() <= 120,
        "Coupon name is required.");
    require(
        input.usagePolicy() != null
            && List.of("PUBLIC_REPEATABLE", "PUBLIC_ONCE_PER_USER", "UNIQUE_ONCE")
                .contains(input.usagePolicy()),
        "Invalid usage policy.");
    require(
        input.discountType() != null
            && List.of("PERCENT", "FIXED_AMOUNT").contains(input.discountType())
            && input.discountValue() > 0
            && (!"PERCENT".equals(input.discountType()) || input.discountValue() <= 100),
        "Invalid discount.");
    require(
        input.endsAt() != null
            && (id != null || input.endsAt().isAfter(now))
            && (input.startsAt() == null || input.startsAt().isBefore(input.endsAt())),
        "A future coupon expiry is required.");
    require(
        input.ticketType() == null
            || policies().stream().anyMatch(p -> p.ticketType().equals(input.ticketType())),
        "Invalid ticket type.");
    var params =
        new MapSqlParameterSource()
            .addValue("code", code)
            .addValue("name", input.name().trim())
            .addValue("usage", input.usagePolicy())
            .addValue("type", input.discountType())
            .addValue("value", input.discountValue())
            .addValue("game", input.gameId())
            .addValue("ticket", input.ticketType())
            .addValue("starts", input.startsAt())
            .addValue("ends", input.endsAt())
            .addValue("active", input.active())
            .addValue("id", id);
    try {
      if (id == null) {
        var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(
            """
            INSERT INTO reservation_coupons(code,name,usage_policy,discount_type,discount_value,game_id,ticket_type,starts_at,ends_at,active)
            VALUES (:code,:name,:usage,:type,:value,:game,:ticket,:starts,:ends,:active)
            """,
            params,
            key,
            new String[] {"id"});
        id = java.util.Objects.requireNonNull(key.getKey()).longValue();
      } else {
        // Existing grants retain their original expiry. Usage policy/code cannot change after
        // issuance.
        Campaign old = findById(id);
        boolean issued =
            Boolean.TRUE.equals(
                jdbc.queryForObject(
                    "SELECT EXISTS(SELECT 1 FROM reservation_coupon_wallet WHERE coupon_id=:id)",
                    Map.of("id", id),
                    Boolean.class));
        require(
            !issued || (old.code().equals(code) && old.usagePolicy().equals(input.usagePolicy())),
            "Issued coupon code and usage policy cannot change.");
        jdbc.update(
            "UPDATE reservation_coupons SET code=:code,name=:name,usage_policy=:usage,discount_type=:type,discount_value=:value,game_id=:game,ticket_type=:ticket,starts_at=:starts,ends_at=:ends,active=:active WHERE id=:id",
            params);
      }
    } catch (org.springframework.dao.DuplicateKeyException exception) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Coupon code already exists.");
    }
    return findById(id);
  }

  private Campaign findById(Long id) {
    return jdbc
        .query("SELECT * FROM reservation_coupons WHERE id=:id", Map.of("id", id), this::row)
        .stream()
        .findFirst()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coupon not found."));
  }

  @Transactional
  public void register(Long userId, String code) {
    Campaign campaign = locked(code);
    var now = OffsetDateTime.now(clock);
    if (!now.isBefore(campaign.endsAt()))
      throw new CouponRegistrationException(
          HttpStatus.BAD_REQUEST, "COUPON_EXPIRED", "Coupon expired.", "사용 기간이 지난 쿠폰입니다.");
    if (!campaign.active())
      throw new CouponRegistrationException(
          HttpStatus.BAD_REQUEST, "COUPON_INACTIVE", "Coupon inactive.", "사용이 중지된 쿠폰입니다.");
    if ("UNIQUE_ONCE".equals(campaign.usagePolicy())) {
      boolean claimed =
          Boolean.TRUE.equals(
              jdbc.queryForObject(
                  "SELECT EXISTS(SELECT 1 FROM reservation_coupon_wallet WHERE coupon_id=:id AND user_id<>:user)",
                  Map.of("id", campaign.id(), "user", userId),
                  Boolean.class));
      if (claimed)
        throw new CouponRegistrationException(
            HttpStatus.CONFLICT,
            "COUPON_ALREADY_CLAIMED",
            "This unique coupon has already been registered.",
            "이미 다른 계정에 등록된 쿠폰입니다.");
    }
    var expiry =
        jdbc.queryForList(
            "SELECT expires_at FROM reservation_coupon_wallet WHERE coupon_id=:id AND user_id=:user",
            Map.of("id", campaign.id(), "user", userId),
            OffsetDateTime.class);
    if (!expiry.isEmpty() && !now.isBefore(expiry.getFirst()))
      throw new CouponRegistrationException(
          HttpStatus.BAD_REQUEST, "COUPON_EXPIRED", "Coupon expired.", "사용 기간이 지난 쿠폰입니다.");
    String usage = usageStatus(campaign, userId, List.of(-1L));
    if ("USED".equals(usage))
      throw new CouponRegistrationException(
          HttpStatus.CONFLICT, "COUPON_ALREADY_USED", "Coupon already used.", "이미 사용한 쿠폰입니다.");
    if ("RESERVED".equals(usage))
      throw new CouponRegistrationException(
          HttpStatus.CONFLICT,
          "COUPON_RESERVED",
          "Coupon reserved.",
          "다른 예매에서 사용 중인 쿠폰입니다. 해당 예매를 확인해 주세요.");
    jdbc.update(
        "INSERT INTO reservation_coupon_wallet(coupon_id,user_id,registered_at,expires_at) VALUES (:id,:user,:now,:ends) ON CONFLICT DO NOTHING",
        Map.of("id", campaign.id(), "user", userId, "now", now, "ends", campaign.endsAt()));
  }

  private Campaign locked(String code) {
    return jdbc
        .query(
            "SELECT * FROM reservation_coupons WHERE code=:code FOR UPDATE",
            Map.of("code", normalize(code)),
            this::row)
        .stream()
        .findFirst()
        .orElseThrow(
            () ->
                new CouponRegistrationException(
                    HttpStatus.NOT_FOUND,
                    "COUPON_INVALID_CODE",
                    "Coupon not found.",
                    "올바르지 않은 쿠폰 번호입니다. 번호를 다시 확인해 주세요."));
  }

  @Transactional(readOnly = true)
  public List<WalletItem> wallet(Long userId) {
    var rows =
        jdbc.query(
            "SELECT c.* FROM reservation_coupons c JOIN reservation_coupon_wallet w ON w.coupon_id=c.id WHERE w.user_id=:user ORDER BY c.id DESC",
            Map.of("user", userId),
            this::row);
    return rows.stream()
        .map(
            c -> {
              OffsetDateTime expiry =
                  jdbc.queryForObject(
                      "SELECT expires_at FROM reservation_coupon_wallet WHERE coupon_id=:id AND user_id=:user",
                      Map.of("id", c.id(), "user", userId),
                      OffsetDateTime.class);
              if (c.endsAt().isBefore(expiry)) expiry = c.endsAt();
              String status =
                  !OffsetDateTime.now(clock).isBefore(expiry)
                      ? "EXPIRED"
                      : !c.active()
                          ? "INACTIVE"
                          : c.startsAt() != null && OffsetDateTime.now(clock).isBefore(c.startsAt())
                              ? "UPCOMING"
                              : usageStatus(c, userId, List.of(-1L));
              return new WalletItem(c, status, expiry);
            })
        .toList();
  }

  private String usageStatus(Campaign c, Long userId, List<Long> excluded) {
    if ("PUBLIC_REPEATABLE".equals(c.usagePolicy())) return "AVAILABLE";
    var params =
        new MapSqlParameterSource()
            .addValue("code", c.code())
            .addValue("user", userId)
            .addValue("ids", excluded)
            .addValue("global", "UNIQUE_ONCE".equals(c.usagePolicy()))
            .addValue("now", OffsetDateTime.now(clock));
    var statuses =
        jdbc.queryForList(
            """
        SELECT status FROM reservations WHERE promotion_code=:code AND id NOT IN (:ids)
        AND (:global OR user_id=:user) AND (status='CONFIRMED' OR (status IN ('HOLDING','PAYMENT_PENDING') AND hold_expires_at>:now))
        """,
            params,
            String.class);
    return statuses.contains("CONFIRMED") ? "USED" : statuses.isEmpty() ? "AVAILABLE" : "RESERVED";
  }

  @Transactional(readOnly = true)
  public List<DiscountPolicy> policies() {
    return jdbc.query(
        "SELECT * FROM reservation_discount_policies ORDER BY ticket_type",
        Map.of(),
        (rs, i) ->
            new DiscountPolicy(
                rs.getString("ticket_type"),
                rs.getInt("percent"),
                rs.getBoolean("requires_proof")));
  }

  @Transactional
  public void savePolicy(DiscountPolicy policy) {
    require(policy.percent() >= 0 && policy.percent() < 100, "Invalid discount percentage.");
    require(
        !"ADULT".equals(policy.ticketType()) || policy.percent() == 0,
        "General tickets must retain their base price.");
    require(
        policies().stream().anyMatch(p -> p.ticketType().equals(policy.ticketType())),
        "Invalid ticket type.");
    jdbc.update(
        "UPDATE reservation_discount_policies SET percent=:percent,requires_proof=:proof WHERE ticket_type=:type",
        Map.of(
            "percent",
            policy.percent(),
            "proof",
            policy.requiresProof(),
            "type",
            policy.ticketType()));
  }

  @Transactional
  public Quote price(
      Long userId,
      List<ReservationRecord> holds,
      String ticketType,
      String code,
      String delivery,
      boolean apply) {
    require(!holds.isEmpty(), "Select seats first.");
    DiscountPolicy policy =
        policies().stream()
            .filter(p -> p.ticketType().equals(ticketType))
            .findFirst()
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid ticket type."));
    require(
        !policy.requiresProof() || "PAPER_PICKUP".equals(delivery),
        "This discount requires proof at the stadium and paper pickup.");
    Campaign c = normalize(code).isEmpty() ? null : locked(code);
    if (c != null) {
      var grant =
          jdbc.query(
              "SELECT expires_at FROM reservation_coupon_wallet WHERE coupon_id=:id AND user_id=:user",
              Map.of("id", c.id(), "user", userId),
              (rs, i) -> rs.getObject(1, OffsetDateTime.class));
      require(!grant.isEmpty(), "Register the coupon in your wallet first.");
      var now = OffsetDateTime.now(clock);
      require(
          c.active()
              && now.isBefore(c.endsAt())
              && now.isBefore(grant.getFirst())
              && (c.startsAt() == null || !now.isBefore(c.startsAt())),
          "Coupon is inactive or expired.");
      require(
          c.gameId() == null || holds.stream().allMatch(h -> c.gameId().equals(h.gameId())),
          "Coupon is not valid for this game.");
      require(
          c.ticketType() == null || c.ticketType().equals(ticketType),
          "Coupon is not valid for this discount target.");
      require(
          "AVAILABLE"
              .equals(
                  usageStatus(
                      c, userId, holds.stream().map(ReservationRecord::reservationId).toList())),
          "Coupon is already used or reserved.");
    }
    List<Integer> base =
        holds.stream()
            .map(h -> h.basePriceSnapshot() == null ? h.priceSnapshot() : h.basePriceSnapshot())
            .toList();
    List<Integer> amounts =
        base.stream().map(b -> b - (int) ((long) b * policy.percent() / 100)).toList();
    int total = Math.toIntExact(amounts.stream().mapToLong(Integer::longValue).sum());
    int couponDiscount = c == null ? 0 : discount(total, c.discountType(), c.discountValue());
    require(
        amounts.stream().allMatch(amount -> amount > 0) && total - couponDiscount >= holds.size(),
        "Zero-amount checkout is not supported. Adjust the discount policy.");
    List<PriceItem> result = new ArrayList<>();
    int remaining = couponDiscount;
    for (int i = 0; i < holds.size(); i++) {
      int reduction = Math.min(remaining, amounts.get(i) - 1);
      remaining -= reduction;
      int amount = amounts.get(i) - reduction;
      result.add(
          new PriceItem(
              holds.get(i).reservationId(), base.get(i), base.get(i) - amount, reduction, amount));
      if (apply) {
        var p =
            new MapSqlParameterSource()
                .addValue("id", holds.get(i).reservationId())
                .addValue("base", base.get(i))
                .addValue("amount", amount)
                .addValue("discount", base.get(i) - amount)
                .addValue("couponDiscount", reduction)
                .addValue("code", c == null ? null : c.code())
                .addValue("type", ticketType)
                .addValue("delivery", delivery)
                .addValue("now", OffsetDateTime.now(clock));
        jdbc.update(
            "UPDATE reservations SET base_price_snapshot=:base,price_snapshot=:amount,discount_amount_snapshot=:discount,promotion_discount_amount_snapshot=:couponDiscount,promotion_code=:code,ticket_type=:type,delivery_method=:delivery,updated_at=:now WHERE id=:id",
            p);
      }
    }
    return new Quote(
        result,
        total - couponDiscount,
        base.stream().mapToInt(Integer::intValue).sum() - total + couponDiscount,
        policy.requiresProof());
  }

  public static int discount(int total, String type, int value) {
    return Math.min(total, "PERCENT".equals(type) ? (int) ((long) total * value / 100) : value);
  }

  public static String normalize(String code) {
    return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
  }

  private void require(boolean condition, String message) {
    if (!condition) throw new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
