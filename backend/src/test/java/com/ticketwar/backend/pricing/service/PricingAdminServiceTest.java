package com.ticketwar.backend.pricing.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.pricing.dto.AdminPromotionCodeRequestDto;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PromotionCode;
import com.ticketwar.backend.pricing.exception.PricingErrorCode;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import com.ticketwar.backend.pricing.repository.PricingPolicyRepository;
import com.ticketwar.backend.pricing.repository.PromotionCodeRepository;
import com.ticketwar.backend.user.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PricingAdminServiceTest {

  @Mock private PricingPolicyRepository pricingPolicyRepository;
  @Mock private BookingAccessGrantRepository bookingAccessGrantRepository;
  @Mock private PromotionCodeRepository promotionCodeRepository;
  @Mock private GameRepository gameRepository;
  @Mock private UserRepository userRepository;
  @Mock private AdminAuditLogService adminAuditLogService;

  private PricingAdminService pricingAdminService;

  @BeforeEach
  void setUp() {
    pricingAdminService =
        new PricingAdminService(
            pricingPolicyRepository,
            bookingAccessGrantRepository,
            promotionCodeRepository,
            gameRepository,
            userRepository,
            adminAuditLogService);
  }

  @Test
  void createPromotionCode_shouldThrowBusinessException_whenCodeAlreadyExistsIgnoreCase() {
    AdminPromotionCodeRequestDto request =
        new AdminPromotionCodeRequestDto(
            " opening10 ",
            "오픈 기념 할인",
            null,
            null,
            null,
            DiscountType.PERCENT,
            10,
            null,
            null,
            true);
    PromotionCode existing =
        PromotionCode.create(
            "OPENING10", "기존 할인", null, null, null, DiscountType.PERCENT, 10, null, null, true);
    when(promotionCodeRepository.findByCodeIgnoreCase("OPENING10"))
        .thenReturn(Optional.of(existing));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> pricingAdminService.createPromotionCode(1L, "POLICY_ADMIN", request));

    assertEquals(PricingErrorCode.PROMOTION_CODE_ALREADY_EXISTS, exception.getErrorCode());
    verify(promotionCodeRepository, never()).save(any(PromotionCode.class));
  }
}
