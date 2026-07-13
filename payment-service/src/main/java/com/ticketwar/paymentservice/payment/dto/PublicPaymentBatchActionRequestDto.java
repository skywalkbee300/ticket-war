package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record PublicPaymentBatchActionRequestDto(
    @NotEmpty List<@NotBlank String> paymentRequestIds, String reason) {}
