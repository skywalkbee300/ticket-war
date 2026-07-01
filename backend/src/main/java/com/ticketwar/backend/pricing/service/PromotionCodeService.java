package com.ticketwar.backend.pricing.service;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PromotionCode;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.exception.PricingErrorCode;
import com.ticketwar.backend.pricing.repository.PromotionCodeRepository;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromotionCodeService {

  private static final List<ReservationStatus> PROMOTION_USAGE_STATUSES =
      List.of(ReservationStatus.HOLDING, ReservationStatus.PAYMENT_PENDING);

  private final PromotionCodeRepository promotionCodeRepository;
  private final ReservationRepository reservationRepository;

  public PromotionCodeService(
      PromotionCodeRepository promotionCodeRepository,
      ReservationRepository reservationRepository) {
    this.promotionCodeRepository = promotionCodeRepository;
    this.reservationRepository = reservationRepository;
  }

  @Transactional(readOnly = true)
  public PromotionDiscount quotePromotion(
      Long userId,
      Game game,
      Seat seat,
      BookingChannel channel,
      TicketType ticketType,
      int currentPrice,
      String promotionCode,
      OffsetDateTime now) {
    String normalizedCode = normalizeCode(promotionCode);
    if (normalizedCode == null) {
      return PromotionDiscount.none();
    }

    PromotionCode promotion =
        promotionCodeRepository
            .findByCodeIgnoreCase(normalizedCode)
            .orElseThrow(() -> new BusinessException(PricingErrorCode.PROMOTION_CODE_NOT_FOUND));

    if (!promotion.isActiveAt(now)) {
      throw new BusinessException(PricingErrorCode.PROMOTION_CODE_NOT_ACTIVE);
    }
    if (!promotion.matches(game, seat, channel, ticketType)) {
      throw new BusinessException(PricingErrorCode.PROMOTION_CODE_SCOPE_MISMATCH);
    }
    if (reservationRepository.existsPromotionUseByUser(
        userId, normalizedCode, PROMOTION_USAGE_STATUSES, ReservationStatus.CONFIRMED, now)) {
      throw new BusinessException(PricingErrorCode.PROMOTION_CODE_ALREADY_USED);
    }

    return new PromotionDiscount(normalizedCode, calculateDiscount(currentPrice, promotion));
  }

  public String normalizeCode(String promotionCode) {
    if (promotionCode == null || promotionCode.isBlank()) {
      return null;
    }
    return promotionCode.trim().toUpperCase(Locale.ROOT);
  }

  private int calculateDiscount(int currentPrice, PromotionCode promotion) {
    int safePrice = Math.max(0, currentPrice);
    int value =
        Math.max(0, promotion.getDiscountValue() == null ? 0 : promotion.getDiscountValue());
    DiscountType discountType =
        promotion.getDiscountType() == null ? DiscountType.NONE : promotion.getDiscountType();
    return switch (discountType) {
      case NONE -> 0;
      case FIXED_AMOUNT -> Math.min(safePrice, value);
      case PERCENT -> Math.min(safePrice, safePrice * Math.min(100, value) / 100);
    };
  }
}
