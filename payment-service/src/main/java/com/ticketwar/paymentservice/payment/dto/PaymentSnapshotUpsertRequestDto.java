package com.ticketwar.paymentservice.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.OffsetDateTime;

public record PaymentSnapshotUpsertRequestDto(
    @NotNull Long paymentId,
    @NotBlank String paymentRequestId,
    @NotNull Long reservationId,
    @NotNull Long gameId,
    @NotNull Long seatId,
    @NotNull Long userId,
    @NotNull @PositiveOrZero Integer amount,
    @NotBlank String status,
    String failReason,
    String providerCode,
    String providerTransactionId,
    String paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested,
    String bookingChannel,
    String bookingAudienceType,
    OffsetDateTime refundableUntil,
    @NotNull Boolean settlementClosed,
    @NotNull OffsetDateTime requestedAt,
    OffsetDateTime respondedAt) {}
