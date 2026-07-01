package com.ticketwar.backend.payment.dto;

import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PaymentBatchEntryItemRequestDto(
    @NotNull @Schema(description = "좌석 ID", example = "101") Long seatId,
    @NotNull @Min(0) @Schema(description = "결제 금액", example = "120000") Integer amount,
    @NotBlank @Schema(description = "멱등 키", example = "checkout-user1-seat101-20260402")
        String idempotencyKey,
    @Schema(description = "권종", example = "ADULT") TicketType ticketType,
    @Schema(description = "프로모션/쿠폰 코드", example = "OPENING10") String promotionCode,
    @Schema(description = "티켓 수령 방식", example = "MOBILE_QR") TicketDeliveryMethod deliveryMethod) {

  public PaymentBatchEntryItemRequestDto(Long seatId, Integer amount, String idempotencyKey) {
    this(seatId, amount, idempotencyKey, null, null, null);
  }
}
