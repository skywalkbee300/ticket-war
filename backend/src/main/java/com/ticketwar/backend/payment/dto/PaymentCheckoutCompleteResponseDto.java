package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record PaymentCheckoutCompleteResponseDto(
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "결제창 결과", example = "SUCCESS") String checkoutResult,
    @Schema(description = "전체 반영 성공 여부") boolean allApplied,
    @Schema(description = "반영 성공 건수", example = "2") int appliedCount,
    @Schema(description = "결제 반영 결과 목록") List<PaymentCheckoutResultItemDto> payments) {}
