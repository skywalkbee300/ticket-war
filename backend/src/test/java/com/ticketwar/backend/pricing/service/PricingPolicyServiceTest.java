package com.ticketwar.backend.pricing.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PricingPolicy;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.repository.PricingPolicyRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PricingPolicyServiceTest {

  @Mock private PricingPolicyRepository pricingPolicyRepository;

  private PricingPolicyService pricingPolicyService;

  @BeforeEach
  void setUp() {
    pricingPolicyService = new PricingPolicyService(pricingPolicyRepository);
  }

  @Test
  void quote_shouldApplyMostSpecificPolicyByPriorityAndScope() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    PricingPolicy globalDiscount =
        PricingPolicy.create(
            "전 경기 성인 5천원 할인",
            null,
            null,
            null,
            BookingChannel.ONLINE,
            TicketType.ADULT,
            null,
            DiscountType.FIXED_AMOUNT,
            5000,
            true,
            1);
    PricingPolicy gameGradeDiscount =
        PricingPolicy.create(
            "Home R석 20% 할인",
            game.getId(),
            "A",
            SeatGrade.R,
            BookingChannel.ONLINE,
            TicketType.ADULT,
            120000,
            DiscountType.PERCENT,
            20,
            true,
            5);
    when(pricingPolicyRepository.findByActiveTrue())
        .thenReturn(List.of(globalDiscount, gameGradeDiscount));

    PricingQuote quote =
        pricingPolicyService.quote(game, seat, BookingChannel.ONLINE, TicketType.ADULT);

    assertEquals(120000, quote.basePrice());
    assertEquals(24000, quote.discountAmount());
    assertEquals(96000, quote.finalPrice());
    assertEquals("Home R석 20% 할인", quote.policyName());
  }

  @Test
  void quote_shouldFallbackToSeatPrice_whenNoPolicyMatches() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    PricingPolicy youthPolicy =
        PricingPolicy.create(
            "청소년 할인",
            game.getId(),
            null,
            null,
            BookingChannel.ONLINE,
            TicketType.YOUTH,
            null,
            DiscountType.PERCENT,
            30,
            true,
            10);
    when(pricingPolicyRepository.findByActiveTrue()).thenReturn(List.of(youthPolicy));

    PricingQuote quote =
        pricingPolicyService.quote(game, seat, BookingChannel.ONLINE, TicketType.ADULT);

    assertEquals(seat.getPrice(), quote.basePrice());
    assertEquals(0, quote.discountAmount());
    assertEquals(seat.getPrice(), quote.finalPrice());
    assertEquals(null, quote.policyName());
  }
}
