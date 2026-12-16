package com.ticketwar.reservationservice.seasonseat;

import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/season-seats")
public class SeasonSeatController {
  private final SeasonSeatService service;

  public SeasonSeatController(SeasonSeatService service) {
    this.service = service;
  }

  public record Catalog(List<SeasonSeatService.Identity> seats) {}

  public record Assignment(SeasonSeatService.FixedSeat fixedSeat) {}

  @PostMapping("/catalog")
  public List<SeasonSeatService.Owner> sync(@RequestBody Catalog request) {
    return service.sync(request.seats());
  }

  @PostMapping
  public Assignment assign(@RequestBody SeasonSeatService.FixedSeat request) {
    return new Assignment(service.assign(request));
  }

  @GetMapping("/{subscriptionId}")
  public Assignment get(@PathVariable Long subscriptionId, @RequestParam Long userId) {
    return new Assignment(service.find(subscriptionId, userId));
  }
}
