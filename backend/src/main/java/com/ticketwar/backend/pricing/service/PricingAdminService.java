package com.ticketwar.backend.pricing.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.cache.OpsCacheNames;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantRequestDto;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyRequestDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPromotionCodeListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPromotionCodeRequestDto;
import com.ticketwar.backend.pricing.dto.AdminPromotionCodeResponseDto;
import com.ticketwar.backend.pricing.entity.BookingAccessGrant;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PricingPolicy;
import com.ticketwar.backend.pricing.entity.PromotionCode;
import com.ticketwar.backend.pricing.exception.PricingErrorCode;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import com.ticketwar.backend.pricing.repository.PricingPolicyRepository;
import com.ticketwar.backend.pricing.repository.PromotionCodeRepository;
import com.ticketwar.backend.user.repository.UserRepository;
import java.util.Locale;
import java.util.Objects;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PricingAdminService {

  private final PricingPolicyRepository pricingPolicyRepository;
  private final BookingAccessGrantRepository bookingAccessGrantRepository;
  private final PromotionCodeRepository promotionCodeRepository;
  private final GameRepository gameRepository;
  private final UserRepository userRepository;
  private final AdminAuditLogService adminAuditLogService;

  public PricingAdminService(
      PricingPolicyRepository pricingPolicyRepository,
      BookingAccessGrantRepository bookingAccessGrantRepository,
      PromotionCodeRepository promotionCodeRepository,
      GameRepository gameRepository,
      UserRepository userRepository,
      AdminAuditLogService adminAuditLogService) {
    this.pricingPolicyRepository = pricingPolicyRepository;
    this.bookingAccessGrantRepository = bookingAccessGrantRepository;
    this.promotionCodeRepository = promotionCodeRepository;
    this.gameRepository = gameRepository;
    this.userRepository = userRepository;
    this.adminAuditLogService = adminAuditLogService;
  }

  @Transactional(readOnly = true)
  public AdminPricingPolicyListResponseDto getPricingPolicies() {
    return new AdminPricingPolicyListResponseDto(
        pricingPolicyRepository.findAllByOrderByPriorityDescIdDesc().stream()
            .map(this::toPolicyResponse)
            .toList());
  }

  @Transactional
  @CacheEvict(cacheNames = OpsCacheNames.ACTIVE_PRICING_POLICIES, allEntries = true)
  public AdminPricingPolicyResponseDto createPricingPolicy(AdminPricingPolicyRequestDto request) {
    validatePricingPolicy(request);
    PricingPolicy policy =
        PricingPolicy.create(
            request.name(),
            request.gameId(),
            request.section(),
            request.grade(),
            request.bookingChannel(),
            request.ticketType(),
            request.basePriceOverride(),
            request.discountType(),
            request.discountValue(),
            request.active(),
            request.priority());
    return toPolicyResponse(pricingPolicyRepository.save(policy));
  }

  @Transactional
  @CacheEvict(cacheNames = OpsCacheNames.ACTIVE_PRICING_POLICIES, allEntries = true)
  public AdminPricingPolicyResponseDto updatePricingPolicy(
      Long policyId, AdminPricingPolicyRequestDto request) {
    validatePricingPolicy(request);
    PricingPolicy policy =
        pricingPolicyRepository
            .findById(policyId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    policy.update(
        request.name(),
        request.gameId(),
        request.section(),
        request.grade(),
        request.bookingChannel(),
        request.ticketType(),
        request.basePriceOverride(),
        request.discountType(),
        request.discountValue(),
        request.active(),
        request.priority());
    return toPolicyResponse(policy);
  }

  @Transactional(readOnly = true)
  public AdminBookingAccessGrantListResponseDto getAccessGrants() {
    return new AdminBookingAccessGrantListResponseDto(
        bookingAccessGrantRepository.findAllByOrderByIdDesc().stream()
            .map(this::toGrantResponse)
            .toList());
  }

  @Transactional
  public AdminBookingAccessGrantResponseDto createAccessGrant(
      AdminBookingAccessGrantRequestDto request) {
    validateAccessGrant(request);
    BookingAccessGrant grant =
        BookingAccessGrant.create(
            request.userId(),
            request.gameId(),
            request.audienceType(),
            request.startsAt(),
            request.endsAt(),
            request.active());
    return toGrantResponse(bookingAccessGrantRepository.save(grant));
  }

  @Transactional(readOnly = true)
  public AdminPromotionCodeListResponseDto getPromotionCodes() {
    return new AdminPromotionCodeListResponseDto(
        promotionCodeRepository.findAllByOrderByIdDesc().stream()
            .map(this::toPromotionResponse)
            .toList());
  }

  @Transactional
  public AdminPromotionCodeResponseDto createPromotionCode(
      Long adminId, String actorRole, AdminPromotionCodeRequestDto request) {
    validatePromotionCode(request);
    validatePromotionCodeUnique(request.code(), null);
    PromotionCode promotion =
        PromotionCode.create(
            request.code(),
            request.name(),
            request.gameId(),
            request.bookingChannel(),
            request.ticketType(),
            request.discountType(),
            request.discountValue(),
            request.startsAt(),
            request.endsAt(),
            request.active());
    PromotionCode saved = promotionCodeRepository.save(promotion);
    adminAuditLogService.record(
        adminId,
        actorRole,
        "PROMOTION_CODE_CREATED",
        "PROMOTION_CODE",
        String.valueOf(saved.getId()),
        saved.getCode(),
        saved.getBookingChannel() == null ? null : saved.getBookingChannel().name(),
        "GAME",
        saved.getGameId() == null ? null : String.valueOf(saved.getGameId()));
    return toPromotionResponse(saved);
  }

  @Transactional
  public AdminPromotionCodeResponseDto updatePromotionCode(
      Long adminId, String actorRole, Long promotionId, AdminPromotionCodeRequestDto request) {
    validatePromotionCode(request);
    PromotionCode promotion =
        promotionCodeRepository
            .findById(promotionId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    validatePromotionCodeUnique(request.code(), promotion.getId());
    promotion.update(
        request.code(),
        request.name(),
        request.gameId(),
        request.bookingChannel(),
        request.ticketType(),
        request.discountType(),
        request.discountValue(),
        request.startsAt(),
        request.endsAt(),
        request.active());
    adminAuditLogService.record(
        adminId,
        actorRole,
        "PROMOTION_CODE_UPDATED",
        "PROMOTION_CODE",
        String.valueOf(promotion.getId()),
        promotion.getCode(),
        promotion.getBookingChannel() == null ? null : promotion.getBookingChannel().name(),
        "GAME",
        promotion.getGameId() == null ? null : String.valueOf(promotion.getGameId()));
    return toPromotionResponse(promotion);
  }

  private void validatePricingPolicy(AdminPricingPolicyRequestDto request) {
    if (request.gameId() != null && !gameRepository.existsById(request.gameId())) {
      throw new BusinessException(GameErrorCode.GAME_NOT_FOUND);
    }
    if (request.basePriceOverride() != null && request.basePriceOverride() < 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    DiscountType discountType =
        request.discountType() == null ? DiscountType.NONE : request.discountType();
    int discountValue = request.discountValue() == null ? 0 : request.discountValue();
    if (discountValue < 0 || (discountType == DiscountType.PERCENT && discountValue > 100)) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private void validateAccessGrant(AdminBookingAccessGrantRequestDto request) {
    if (!userRepository.existsById(request.userId())) {
      throw new BusinessException(CommonErrorCode.NOT_FOUND);
    }
    if (request.gameId() != null && !gameRepository.existsById(request.gameId())) {
      throw new BusinessException(GameErrorCode.GAME_NOT_FOUND);
    }
    if (!request.startsAt().isBefore(request.endsAt())) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private void validatePromotionCode(AdminPromotionCodeRequestDto request) {
    if (request.code() == null || request.code().isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    if (request.gameId() != null && !gameRepository.existsById(request.gameId())) {
      throw new BusinessException(GameErrorCode.GAME_NOT_FOUND);
    }
    DiscountType discountType =
        request.discountType() == null ? DiscountType.NONE : request.discountType();
    int discountValue = request.discountValue() == null ? 0 : request.discountValue();
    if (discountValue < 0 || (discountType == DiscountType.PERCENT && discountValue > 100)) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    if (request.startsAt() != null
        && request.endsAt() != null
        && !request.startsAt().isBefore(request.endsAt())) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private void validatePromotionCodeUnique(String code, Long currentPromotionId) {
    String normalizedCode = code.trim().toUpperCase(Locale.ROOT);
    promotionCodeRepository
        .findByCodeIgnoreCase(normalizedCode)
        .filter(
            existing ->
                currentPromotionId == null || !Objects.equals(existing.getId(), currentPromotionId))
        .ifPresent(
            existing -> {
              throw new BusinessException(PricingErrorCode.PROMOTION_CODE_ALREADY_EXISTS);
            });
  }

  private AdminPricingPolicyResponseDto toPolicyResponse(PricingPolicy policy) {
    return new AdminPricingPolicyResponseDto(
        policy.getId(),
        policy.getName(),
        policy.getGameId(),
        policy.getSection(),
        policy.getGrade(),
        policy.getBookingChannel(),
        policy.getTicketType(),
        policy.getBasePriceOverride(),
        policy.getDiscountType(),
        policy.getDiscountValue(),
        policy.getActive(),
        policy.getPriority());
  }

  private AdminBookingAccessGrantResponseDto toGrantResponse(BookingAccessGrant grant) {
    return new AdminBookingAccessGrantResponseDto(
        grant.getId(),
        grant.getUserId(),
        grant.getGameId(),
        grant.getAudienceType(),
        grant.getStartsAt(),
        grant.getEndsAt(),
        grant.getActive());
  }

  private AdminPromotionCodeResponseDto toPromotionResponse(PromotionCode promotion) {
    return new AdminPromotionCodeResponseDto(
        promotion.getId(),
        promotion.getCode(),
        promotion.getName(),
        promotion.getGameId(),
        promotion.getBookingChannel(),
        promotion.getTicketType(),
        promotion.getDiscountType(),
        promotion.getDiscountValue(),
        promotion.getStartsAt(),
        promotion.getEndsAt(),
        promotion.getActive());
  }
}
