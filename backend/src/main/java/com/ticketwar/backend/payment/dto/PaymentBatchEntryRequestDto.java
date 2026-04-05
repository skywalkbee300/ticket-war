package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PaymentBatchEntryRequestDto(
    @NotNull @Schema(description = "경기 ID", example = "1") Long gameId,
    @NotEmpty @Valid @Schema(description = "결제 진입 항목 목록")
        List<PaymentBatchEntryItemRequestDto> items) {}
