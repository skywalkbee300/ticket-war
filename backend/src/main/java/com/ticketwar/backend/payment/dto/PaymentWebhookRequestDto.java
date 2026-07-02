package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record PaymentWebhookRequestDto(
    @NotBlank @Schema(description = "웹훅 이벤트 ID", example = "evt_20260405_001") String eventId,
    @NotBlank @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,
    @NotBlank @Schema(description = "이벤트 타입", example = "PAYMENT_SUCCEEDED") String eventType,
    @Schema(description = "실패 사유(실패 이벤트일 때만 사용)", example = "PG timeout") String reason,
    @Schema(description = "PG 공급자 코드", example = "TICKET_WAR_LIVE") String providerCode,
    @Schema(description = "PG 거래 ID", example = "tx_123") String providerTransactionId,
    @Schema(description = "결제수단 타입", example = "CARD") String paymentMethodType,
    @Schema(description = "결제수단 표시명", example = "신용카드") String paymentMethodLabel,
    @Schema(description = "영수증/거래명세 번호", example = "rcpt_123") String receiptNumber,
    @Schema(description = "공급가액", example = "109091") Integer supplyAmount,
    @Schema(description = "부가세", example = "10909") Integer vatAmount,
    @Schema(description = "현금영수증 요청 여부", example = "false") Boolean cashReceiptRequested,
    @Schema(description = "세금계산서 요청 여부", example = "false") Boolean taxInvoiceRequested) {

  public PaymentWebhookRequestDto(
      String eventId, String paymentRequestId, String eventType, String reason) {
    this(
        eventId,
        paymentRequestId,
        eventType,
        reason,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
