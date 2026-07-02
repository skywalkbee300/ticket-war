package com.ticketwar.backend.pricing.service;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.global.cache.OpsCacheNames;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PricingPolicy;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.repository.PricingPolicyRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PricingPolicyService {

  private final PricingPolicyRepository pricingPolicyRepository;

  public PricingPolicyService(PricingPolicyRepository pricingPolicyRepository) {
    this.pricingPolicyRepository = pricingPolicyRepository;
  }

  @Transactional(readOnly = true)
  public PricingQuote quoteDefault(Game game, Seat seat) {
    return quote(game, seat, BookingChannel.ONLINE, TicketType.ADULT);
  }

  @Transactional(readOnly = true)
  public PricingQuote quote(Game game, Seat seat, BookingChannel channel, TicketType ticketType) {
    return quoteWithPolicies(
        game, seat, channel, ticketType, pricingPolicyRepository.findByActiveTrue());
  }

  @Transactional(readOnly = true)
  @Cacheable(cacheNames = OpsCacheNames.ACTIVE_PRICING_POLICIES)
  public List<PricingPolicy> getActivePolicies() {
    return pricingPolicyRepository.findByActiveTrue();
  }

  public PricingQuote quoteDefaultWithPolicies(
      Game game, Seat seat, List<PricingPolicy> activePolicies) {
    return quoteWithPolicies(game, seat, BookingChannel.ONLINE, TicketType.ADULT, activePolicies);
  }

  private PricingQuote quoteWithPolicies(
      Game game,
      Seat seat,
      BookingChannel channel,
      TicketType ticketType,
      List<PricingPolicy> activePolicies) {
    TicketType normalizedTicketType = ticketType == null ? TicketType.ADULT : ticketType;
    BookingChannel normalizedChannel = channel == null ? BookingChannel.ONLINE : channel;
    PricingPolicy policy =
        activePolicies.stream()
            .filter(
                candidate ->
                    matches(candidate, game, seat, normalizedChannel, normalizedTicketType))
            .max(
                Comparator.comparingInt(
                    candidate -> score(candidate, game, seat, normalizedChannel)))
            .orElse(null);

    int basePrice = seat.getPrice();
    if (policy != null && policy.getBasePriceOverride() != null) {
      basePrice = policy.getBasePriceOverride();
    }
    int discountAmount = policy == null ? 0 : calculateDiscount(basePrice, policy);
    int finalPrice = Math.max(0, basePrice - discountAmount);
    return new PricingQuote(
        basePrice,
        discountAmount,
        finalPrice,
        normalizedTicketType,
        policy == null ? DiscountType.NONE : policy.getDiscountType(),
        policy == null ? null : policy.getName(),
        policy == null ? null : policy.getId());
  }

  private boolean matches(
      PricingPolicy policy, Game game, Seat seat, BookingChannel channel, TicketType ticketType) {
    if (policy.getGameId() != null && !policy.getGameId().equals(game.getId())) {
      return false;
    }
    if (policy.getSection() != null && !policy.getSection().equalsIgnoreCase(seat.getSection())) {
      return false;
    }
    if (policy.getGrade() != null && policy.getGrade() != seat.getGrade()) {
      return false;
    }
    if (policy.getBookingChannel() != null && policy.getBookingChannel() != channel) {
      return false;
    }
    return policy.getTicketType() == ticketType;
  }

  private int score(PricingPolicy policy, Game game, Seat seat, BookingChannel channel) {
    int score = policy.getPriority() == null ? 0 : policy.getPriority() * 1000;
    if (policy.getGameId() != null && policy.getGameId().equals(game.getId())) {
      score += 200;
    }
    if (policy.getSection() != null && policy.getSection().equalsIgnoreCase(seat.getSection())) {
      score += 80;
    }
    if (policy.getGrade() != null && policy.getGrade() == seat.getGrade()) {
      score += 40;
    }
    if (policy.getBookingChannel() != null && policy.getBookingChannel() == channel) {
      score += 20;
    }
    return score;
  }

  private int calculateDiscount(int basePrice, PricingPolicy policy) {
    int value = Math.max(0, policy.getDiscountValue() == null ? 0 : policy.getDiscountValue());
    return switch (policy.getDiscountType()) {
      case NONE -> 0;
      case FIXED_AMOUNT -> Math.min(basePrice, value);
      case PERCENT -> Math.min(basePrice, basePrice * Math.min(100, value) / 100);
    };
  }
}
