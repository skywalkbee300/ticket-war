package com.ticketwar.backend.pricing.service;

import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantRequestDto;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyRequestDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyResponseDto;
import com.ticketwar.backend.pricing.entity.BookingAccessGrant;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PricingPolicy;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import com.ticketwar.backend.pricing.repository.PricingPolicyRepository;
import com.ticketwar.backend.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PricingAdminService {

  private final PricingPolicyRepository pricingPolicyRepository;
  private final BookingAccessGrantRepository bookingAccessGrantRepository;
  private final GameRepository gameRepository;
  private final UserRepository userRepository;

  public PricingAdminService(
      PricingPolicyRepository pricingPolicyRepository,
      BookingAccessGrantRepository bookingAccessGrantRepository,
      GameRepository gameRepository,
      UserRepository userRepository) {
    this.pricingPolicyRepository = pricingPolicyRepository;
    this.bookingAccessGrantRepository = bookingAccessGrantRepository;
    this.gameRepository = gameRepository;
    this.userRepository = userRepository;
  }

  @Transactional(readOnly = true)
  public AdminPricingPolicyListResponseDto getPricingPolicies() {
    return new AdminPricingPolicyListResponseDto(
        pricingPolicyRepository.findAllByOrderByPriorityDescIdDesc().stream()
            .map(this::toPolicyResponse)
            .toList());
  }

  @Transactional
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
}
