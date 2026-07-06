package com.ticketwar.reportingservice.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.OffsetDateTime;

public record AdminPgTransactionDto(
    @NotBlank String paymentRequestId,
    String providerTransactionId,
    @NotBlank String status,
    @NotNull @PositiveOrZero Integer amount,
    OffsetDateTime occurredAt,
    String paymentMethodType) {

  public AdminPgTransactionDto(
      String paymentRequestId,
      String providerTransactionId,
      String status,
      Integer amount,
      OffsetDateTime occurredAt) {
    this(paymentRequestId, providerTransactionId, status, amount, occurredAt, null);
  }
}
