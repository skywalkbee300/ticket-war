package com.ticketwar.reservationservice.coupon;

import com.ticketwar.reservationservice.config.GatewayIdentityFilter;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class CouponController {
  @ExceptionHandler(CouponRegistrationException.class)
  public org.springframework.http.ResponseEntity<?> registrationError(
      CouponRegistrationException error) {
    return org.springframework.http.ResponseEntity.status(error.getStatusCode())
        .body(Map.of("code", error.code(), "detail", error.userMessage()));
  }

  private final CouponService coupons;
  private final ReservationCommandStore reservations;
  private final Clock clock;

  public CouponController(
      CouponService coupons, ReservationCommandStore reservations, Clock clock) {
    this.coupons = coupons;
    this.reservations = reservations;
    this.clock = clock;
  }

  public record Registration(@NotBlank @Size(max = 60) String code) {}

  public record QuoteRequest(
      @NotEmpty @Size(max = 2) List<Long> reservationIds,
      @NotBlank String ticketType,
      String code,
      @NotBlank String deliveryMethod) {}

  @GetMapping("/api/v1/coupons")
  public Map<String, ?> wallet(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long user) {
    return Map.of("coupons", coupons.wallet(user));
  }

  @PostMapping("/api/v1/coupons/register")
  public Map<String, ?> register(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long user,
      @Valid @RequestBody Registration request) {
    coupons.register(user, request.code());
    return wallet(user);
  }

  @GetMapping("/api/v1/coupons/discount-policies")
  public Map<String, ?> policies() {
    return Map.of("policies", coupons.policies());
  }

  @PostMapping("/api/v1/coupons/quote")
  @Transactional
  public CouponService.Quote quote(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long user,
      @Valid @RequestBody QuoteRequest request) {
    if (request.reservationIds().stream().anyMatch(id -> id == null || id <= 0)
        || request.reservationIds().stream().distinct().count() != request.reservationIds().size())
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Unique reservation ids are required.");
    List<ReservationRecord> holds =
        request.reservationIds().stream()
            .sorted()
            .map(
                id ->
                    reservations
                        .findByIdForUpdate(id)
                        .orElseThrow(
                            () ->
                                new ResponseStatusException(
                                    HttpStatus.NOT_FOUND, "Reservation not found.")))
            .toList();
    for (var hold : holds) {
      if (!hold.userId().equals(user))
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found.");
      if (!List.of("HOLDING", "PAYMENT_PENDING").contains(hold.status().name())
          || hold.holdExpiresAt() == null
          || !OffsetDateTime.now(clock).isBefore(hold.holdExpiresAt()))
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment hold expired.");
    }
    if (holds.stream().map(ReservationRecord::gameId).distinct().count() != 1)
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "One game per checkout is required.");
    return coupons.price(
        user, holds, request.ticketType(), request.code(), request.deliveryMethod(), false);
  }

  private void admin(String role) {
    if (!List.of("SUPER_ADMIN", "POLICY_ADMIN", "GAME_ADMIN").contains(role))
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Coupon administration is not permitted.");
  }

  @GetMapping("/api/v1/admin/coupons")
  public Map<String, ?> campaigns(
      @RequestAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE) String role) {
    admin(role);
    return Map.of("coupons", coupons.campaigns());
  }

  @PostMapping("/api/v1/admin/coupons")
  public CouponService.Campaign create(
      @RequestAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE) String role,
      @RequestBody CouponService.CampaignInput input) {
    admin(role);
    return coupons.save(null, input);
  }

  @PutMapping("/api/v1/admin/coupons/{id}")
  public CouponService.Campaign update(
      @RequestAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE) String role,
      @PathVariable Long id,
      @RequestBody CouponService.CampaignInput input) {
    admin(role);
    return coupons.save(id, input);
  }

  @PutMapping("/api/v1/admin/coupons/discount-policies")
  public Map<String, ?> policy(
      @RequestAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE) String role,
      @RequestBody CouponService.DiscountPolicy policy) {
    admin(role);
    coupons.savePolicy(policy);
    return policies();
  }
}
