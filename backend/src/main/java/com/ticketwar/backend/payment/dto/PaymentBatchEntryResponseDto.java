package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record PaymentBatchEntryResponseDto(
    @Schema(description = "결제 진입 결과 목록") List<PaymentEntryResponseDto> payments) {}
