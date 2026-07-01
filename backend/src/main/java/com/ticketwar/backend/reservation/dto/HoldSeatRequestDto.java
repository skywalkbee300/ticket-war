package com.ticketwar.backend.reservation.dto;

import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record HoldSeatRequestDto(
    @NotNull @Schema(description = "경기 ID", example = "1") Long gameId,
    @NotNull @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "권종", example = "ADULT") TicketType ticketType,
    @Schema(description = "프로모션/쿠폰 코드", example = "OPENING10") String promotionCode,
    @Schema(description = "티켓 수령 방식", example = "MOBILE_QR") TicketDeliveryMethod deliveryMethod) {

  public HoldSeatRequestDto(Long gameId, Long seatId) {
    this(gameId, seatId, null, null, null);
  }
}
