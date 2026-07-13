package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PublicPaymentBatchEntryRequestDto(
    @NotNull Long gameId,
    @NotEmpty @Size(max = 2) List<@Valid PublicPaymentBatchEntryItemRequestDto> items) {}
