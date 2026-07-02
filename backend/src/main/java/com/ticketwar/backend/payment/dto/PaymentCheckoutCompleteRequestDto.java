package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PaymentCheckoutCompleteRequestDto(
    @Schema(description = "결제창 세션 토큰") String checkoutToken,
    @Schema(description = "결제창 결과(선택)", example = "SUCCESS") String outcome,
    @Schema(description = "PG 공급자 코드(선택)", example = "TICKET_WAR_SANDBOX") String provider,
    @Schema(description = "PG 상태 코드(선택)", example = "PAID") String providerStatus,
    @Schema(description = "PG 거래 ID(선택)", example = "tx_20260406120000123")
        String providerTransactionId,
    @Schema(description = "실패/취소 사유", example = "사용자 결제 취소") String reason,
    @Schema(description = "결제수단 타입", example = "CARD") String paymentMethodType,
    @Schema(description = "결제수단 표시명", example = "신용카드") String paymentMethodLabel,
    @Schema(description = "영수증/거래명세 번호", example = "rcpt_20260406120000123") String receiptNumber,
    @Schema(description = "공급가액", example = "109091") Integer supplyAmount,
    @Schema(description = "부가세", example = "10909") Integer vatAmount,
    @Schema(description = "현금영수증 요청 여부", example = "false") Boolean cashReceiptRequested,
    @Schema(description = "세금계산서 요청 여부", example = "false") Boolean taxInvoiceRequested) {

  public PaymentCheckoutCompleteRequestDto(
      String checkoutToken,
      String outcome,
      String provider,
      String providerStatus,
      String providerTransactionId,
      String reason) {
    this(
        checkoutToken,
        outcome,
        provider,
        providerStatus,
        providerTransactionId,
        reason,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
