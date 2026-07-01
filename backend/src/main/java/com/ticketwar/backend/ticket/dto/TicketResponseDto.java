package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record TicketResponseDto(
    @Schema(description = "티켓 번호", example = "tk_0d1f74572f4f4d5ba6ea0ec63a6f8f31")
        String ticketNumber,
    @Schema(description = "결제 요청 ID", example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
        String paymentRequestId,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "구장명", example = "잠실야구장") String stadiumName,
    @Schema(description = "홈팀", example = "두산") String homeTeam,
    @Schema(description = "원정팀", example = "LG") String awayTeam,
    @Schema(description = "경기 시작 시각", example = "2026-05-10T18:30:00+09:00")
        OffsetDateTime startsAt,
    @Schema(description = "경기 상태", example = "SCHEDULED") String gameStatus,
    @Schema(description = "경기 상태 사유", example = "우천 취소") String gameStatusReason,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "구역", example = "R") String section,
    @Schema(description = "열", example = "A") String rowLabel,
    @Schema(description = "좌석 번호", example = "12") Integer seatNumber,
    @Schema(description = "예매 채널", example = "INVITATION") String bookingChannel,
    @Schema(description = "예매 채널 표시명", example = "초청 티켓") String bookingChannelLabel,
    @Schema(description = "예매 채널 안내 문구", example = "구단 초청으로 발급된 티켓입니다.") String bookingChannelGuide,
    @Schema(description = "결제/발급 표시 문구", example = "초청 발급") String paymentDisplayText,
    @Schema(description = "권종", example = "ADULT") String ticketType,
    @Schema(description = "최종 결제 가격 스냅샷", example = "90000") Integer priceSnapshot,
    @Schema(description = "기준 가격 스냅샷", example = "100000") Integer basePriceSnapshot,
    @Schema(description = "총 할인 금액 스냅샷", example = "10000") Integer discountAmountSnapshot,
    @Schema(description = "적용 프로모션 코드", example = "OPENING10") String promotionCode,
    @Schema(description = "프로모션 할인 금액", example = "5000") Integer promotionDiscountAmount,
    @Schema(description = "티켓 수령 방식", example = "MOBILE_QR") String deliveryMethod,
    @Schema(description = "티켓 수령 방식 표시명", example = "모바일 QR") String deliveryMethodLabel,
    @Schema(description = "티켓 수령 방식 안내 문구", example = "모바일 QR로만 입장할 수 있습니다.")
        String deliveryMethodGuide,
    @Schema(description = "티켓 상태", example = "ISSUED") String status,
    @Schema(description = "발권 시각", example = "2026-05-10T18:20:00+09:00") OffsetDateTime issuedAt,
    @Schema(description = "검표 시각", example = "2026-05-10T18:28:00+09:00")
        OffsetDateTime checkedInAt,
    @Schema(description = "선물 받은 티켓 여부", example = "true") boolean gifted,
    @Schema(description = "선물 보낸 사용자 ID", example = "10") Long giftedFromUserId,
    @Schema(description = "선물 받은 사용자 ID", example = "20") Long giftedToUserId,
    @Schema(description = "선물 상태", example = "PENDING") String giftStatus,
    @Schema(description = "선물 요청 시각", example = "2026-05-10T18:21:00+09:00")
        OffsetDateTime giftRequestedAt,
    @Schema(description = "선물 응답 시각", example = "2026-05-10T18:25:00+09:00")
        OffsetDateTime giftRespondedAt,
    @Schema(description = "선물 요청 만료 시각", example = "2026-05-11T18:21:00+09:00")
        OffsetDateTime giftExpiresAt,
    @Schema(description = "선물 받은 시각", example = "2026-05-10T18:21:00+09:00")
        OffsetDateTime giftedAt,
    @Schema(description = "선물 메시지", example = "즐겁게 보고 와!") String giftMessage,
    @Schema(description = "선물 수락 가능 여부", example = "true") boolean canAcceptGift,
    @Schema(description = "선물 거절 가능 여부", example = "true") boolean canDeclineGift,
    @Schema(description = "선물 회수 가능 여부", example = "true") boolean canRevokeGift,
    @Schema(description = "서명 QR 토큰", example = "ticket-qr-token-example") String qrToken) {

  public TicketResponseDto(
      String ticketNumber,
      String paymentRequestId,
      Long gameId,
      String stadiumName,
      String homeTeam,
      String awayTeam,
      OffsetDateTime startsAt,
      Long seatId,
      String section,
      String rowLabel,
      Integer seatNumber,
      String status,
      OffsetDateTime issuedAt,
      OffsetDateTime checkedInAt,
      String qrToken) {
    this(
        ticketNumber,
        paymentRequestId,
        gameId,
        stadiumName,
        homeTeam,
        awayTeam,
        startsAt,
        "SCHEDULED",
        null,
        seatId,
        section,
        rowLabel,
        seatNumber,
        "ONLINE",
        "일반 예매",
        "온라인 예매로 발급된 티켓입니다.",
        "결제 정보 없음",
        "ADULT",
        null,
        null,
        null,
        null,
        null,
        "MOBILE_QR",
        "모바일 QR",
        "모바일 QR로만 입장할 수 있습니다. 현장 종이 티켓 출력은 지원하지 않습니다.",
        status,
        issuedAt,
        checkedInAt,
        false,
        null,
        null,
        "NONE",
        null,
        null,
        null,
        null,
        null,
        false,
        false,
        false,
        qrToken);
  }
}
