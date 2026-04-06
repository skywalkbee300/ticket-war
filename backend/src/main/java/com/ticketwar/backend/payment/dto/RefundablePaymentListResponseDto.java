package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record RefundablePaymentListResponseDto(
    @Schema(description = "환불 가능한 결제 목록") List<RefundablePaymentItemResponseDto> payments) {}
