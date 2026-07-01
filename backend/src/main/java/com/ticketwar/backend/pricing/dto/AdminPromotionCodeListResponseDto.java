package com.ticketwar.backend.pricing.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record AdminPromotionCodeListResponseDto(
    @Schema(description = "프로모션 코드 목록") List<AdminPromotionCodeResponseDto> promotions) {}
