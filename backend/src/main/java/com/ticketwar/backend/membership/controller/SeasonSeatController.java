package com.ticketwar.backend.membership.controller;

import com.ticketwar.backend.integration.reservationservice.SeasonSeatContract;
import com.ticketwar.backend.membership.service.SeasonSeatMembershipService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/memberships/season-pass/fixed-seat")
public class SeasonSeatController {
  private final SeasonSeatMembershipService service;

  public SeasonSeatController(SeasonSeatMembershipService service) {
    this.service = service;
  }

  public record Request(@NotBlank String planCode, @NotNull @Positive Long seatId) {}

  @GetMapping
  public SeasonSeatMembershipService.Options options(
      @AuthenticationPrincipal Long user, @RequestParam String planCode) {
    return service.options(user, planCode);
  }

  @PostMapping
  public SeasonSeatContract.Assignment assign(
      @AuthenticationPrincipal Long user, @Valid @RequestBody Request request) {
    return service.assign(user, request.planCode(), request.seatId());
  }
}
