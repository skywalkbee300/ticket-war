package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record PaymentBatchResultResponseDto(
    @Schema(description = "결제 결과 목록") List<PaymentResultResponseDto> payments) {}
