package com.ticketwar.backend.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record PaymentReceiptResponseDto(
    @Schema(description = "결제 요청 ID", example = "pay_123") String paymentRequestId,
    @Schema(description = "결제 상태", example = "SUCCESS") String paymentStatus,
    @Schema(description = "영수증/거래명세 번호", example = "TW-pay_123") String receiptNumber,
    @Schema(description = "PG 공급자 코드", example = "TICKET_WAR_SANDBOX") String providerCode,
    @Schema(description = "PG 거래 ID", example = "tx_123") String providerTransactionId,
    @Schema(description = "결제수단 타입", example = "CARD") String paymentMethodType,
    @Schema(description = "결제수단 표시명", example = "신용카드") String paymentMethodLabel,
    @Schema(description = "결제 금액", example = "120000") Integer amount,
    @Schema(description = "공급가액", example = "109091") Integer supplyAmount,
    @Schema(description = "부가세", example = "10909") Integer vatAmount,
    @Schema(description = "현금영수증 요청 여부", example = "false") boolean cashReceiptRequested,
    @Schema(description = "세금계산서 요청 여부", example = "false") boolean taxInvoiceRequested,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "예약 ID", example = "1001") Long reservationId,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "결제 요청 시각") OffsetDateTime requestedAt,
    @Schema(description = "결제 응답 시각") OffsetDateTime respondedAt) {}
