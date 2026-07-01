package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record HoldSeatResponseDto(
    @Schema(description = "예약 ID", example = "1001") Long reservationId,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "좌석 상태", example = "HELD") String seatStatus,
    @Schema(description = "Hold 만료 시각", example = "2026-04-02T10:30:00+09:00")
        OffsetDateTime holdExpiresAt,
    @Schema(description = "최종 결제 가격 스냅샷", example = "90000") Integer price,
    @Schema(description = "기준 가격 스냅샷", example = "100000") Integer basePrice,
    @Schema(description = "총 할인 금액 스냅샷", example = "10000") Integer discountAmount,
    @Schema(description = "권종", example = "YOUTH") String ticketType,
    @Schema(description = "적용 가격 정책명", example = "청소년 주중 할인") String pricingPolicyName,
    @Schema(description = "적용 프로모션 코드", example = "OPENING10") String promotionCode,
    @Schema(description = "프로모션 할인 금액", example = "5000") Integer promotionDiscountAmount,
    @Schema(description = "티켓 수령 방식", example = "MOBILE_QR") String deliveryMethod,
    @Schema(description = "티켓 수령 방식 표시명", example = "모바일 QR") String deliveryMethodLabel,
    @Schema(description = "티켓 수령 방식 안내 문구", example = "모바일 QR로만 입장할 수 있습니다.")
        String deliveryMethodGuide) {

  public HoldSeatResponseDto(
      Long reservationId,
      Long gameId,
      Long seatId,
      String seatStatus,
      OffsetDateTime holdExpiresAt) {
    this(
        reservationId,
        gameId,
        seatId,
        seatStatus,
        holdExpiresAt,
        null,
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
