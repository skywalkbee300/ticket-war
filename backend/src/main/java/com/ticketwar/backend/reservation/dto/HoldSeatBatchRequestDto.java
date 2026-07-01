package com.ticketwar.backend.reservation.dto;

import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record HoldSeatBatchRequestDto(
    @NotNull @Schema(description = "경기 ID", example = "1") Long gameId,
    @NotEmpty
        @Size(max = 2)
        @Schema(description = "동시에 선점할 좌석 ID 목록(최대 2석)", example = "[101, 102]")
        List<@NotNull Long> seatIds,
    @Schema(description = "권종", example = "ADULT") TicketType ticketType,
    @Schema(description = "프로모션/쿠폰 코드", example = "OPENING10") String promotionCode,
    @Schema(description = "티켓 수령 방식", example = "MOBILE_QR") TicketDeliveryMethod deliveryMethod) {

  public HoldSeatBatchRequestDto(Long gameId, List<Long> seatIds) {
    this(gameId, seatIds, null, null, null);
  }
}
