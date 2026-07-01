package com.ticketwar.backend.pricing.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PromotionCode;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.exception.PricingErrorCode;
import com.ticketwar.backend.pricing.repository.PromotionCodeRepository;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PromotionCodeServiceTest {

  @Mock private PromotionCodeRepository promotionCodeRepository;
  @Mock private ReservationRepository reservationRepository;

  private PromotionCodeService promotionCodeService;

  @BeforeEach
  void setUp() {
    promotionCodeService = new PromotionCodeService(promotionCodeRepository, reservationRepository);
  }

  @Test
  void quotePromotion_shouldReturnNone_whenCodeBlank() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);

    PromotionDiscount discount =
        promotionCodeService.quotePromotion(
            10L,
            game,
            seat,
            BookingChannel.ONLINE,
            TicketType.ADULT,
            100_000,
            " ",
            OffsetDateTime.now());

    assertNull(discount.code());
    assertEquals(0, discount.discountAmount());
  }

  @Test
  void quotePromotion_shouldCalculatePercentDiscount_whenCodeIsValid() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    PromotionCode promotion =
        PromotionCode.create(
            "opening10",
            "개막전 할인",
            game.getId(),
            BookingChannel.ONLINE,
            TicketType.ADULT,
            DiscountType.PERCENT,
            10,
            OffsetDateTime.now().minusMinutes(1),
            OffsetDateTime.now().plusDays(1),
            true);

    when(promotionCodeRepository.findByCodeIgnoreCase("OPENING10"))
        .thenReturn(Optional.of(promotion));
    when(reservationRepository.existsPromotionUseByUser(
            eq(10L), eq("OPENING10"), anyList(), eq(ReservationStatus.CONFIRMED), any()))
        .thenReturn(false);

    PromotionDiscount discount =
        promotionCodeService.quotePromotion(
            10L,
            game,
            seat,
            BookingChannel.ONLINE,
            TicketType.ADULT,
            100_000,
            "opening10",
            OffsetDateTime.now());

    assertEquals("OPENING10", discount.code());
    assertEquals(10_000, discount.discountAmount());
  }

  @Test
  void quotePromotion_shouldThrow_whenScopeDoesNotMatch() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    PromotionCode promotion =
        PromotionCode.create(
            "youth5",
            "청소년 할인",
            game.getId(),
            BookingChannel.ONLINE,
            TicketType.YOUTH,
            DiscountType.FIXED_AMOUNT,
            5_000,
            null,
            null,
            true);

    when(promotionCodeRepository.findByCodeIgnoreCase("YOUTH5")).thenReturn(Optional.of(promotion));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                promotionCodeService.quotePromotion(
                    10L,
                    game,
                    seat,
                    BookingChannel.ONLINE,
                    TicketType.ADULT,
                    100_000,
                    "youth5",
                    OffsetDateTime.now()));

    assertEquals(PricingErrorCode.PROMOTION_CODE_SCOPE_MISMATCH, exception.getErrorCode());
  }

  @Test
  void quotePromotion_shouldThrow_whenAlreadyUsedByUser() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    PromotionCode promotion =
        PromotionCode.create(
            "once5", "1회 쿠폰", null, null, null, DiscountType.FIXED_AMOUNT, 5_000, null, null, true);

    when(promotionCodeRepository.findByCodeIgnoreCase("ONCE5")).thenReturn(Optional.of(promotion));
    when(reservationRepository.existsPromotionUseByUser(
            anyLong(), eq("ONCE5"), anyList(), eq(ReservationStatus.CONFIRMED), any()))
        .thenReturn(true);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                promotionCodeService.quotePromotion(
                    10L,
                    game,
                    seat,
                    BookingChannel.ONLINE,
                    TicketType.ADULT,
                    100_000,
                    "once5",
                    OffsetDateTime.now()));

    assertEquals(PricingErrorCode.PROMOTION_CODE_ALREADY_USED, exception.getErrorCode());
  }
}
