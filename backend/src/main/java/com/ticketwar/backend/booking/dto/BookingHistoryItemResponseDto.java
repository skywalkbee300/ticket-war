package com.ticketwar.backend.booking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

public record BookingHistoryItemResponseDto(
    @Schema(description = "예약 ID", example = "1001") Long reservationId,
    @Schema(description = "예매 통합 상태", example = "CONFIRMED") String bookingStatus,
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
    @Schema(description = "좌석 등급", example = "R") String seatGrade,
    @Schema(description = "좌석 가격", example = "120000") Integer price,
    @Schema(description = "예매 채널", example = "SEASON_TICKET") String bookingChannel,
    @Schema(description = "예매 채널 표시명", example = "시즌권") String bookingChannelLabel,
    @Schema(description = "예매 채널 안내 문구", example = "시즌권 혜택으로 발급된 티켓입니다.")
        String bookingChannelGuide,
    @Schema(description = "결제/발급 표시 문구", example = "시즌권 발급") String paymentDisplayText,
    @Schema(description = "예약 상태", example = "CONFIRMED") String reservationStatus,
    @Schema(description = "Hold 만료 시각", example = "2026-05-10T18:20:00+09:00")
        OffsetDateTime holdExpiresAt,
    @Schema(description = "예약 생성 시각", example = "2026-05-10T18:10:00") LocalDateTime reservedAt,
    @Schema(description = "결제 요청 ID", example = "pay_123") String paymentRequestId,
    @Schema(description = "결제 상태", example = "SUCCESS") String paymentStatus,
    @Schema(description = "결제 금액", example = "120000") Integer paymentAmount,
    @Schema(description = "결제 요청 시각", example = "2026-05-10T18:15:00+09:00")
        OffsetDateTime paymentRequestedAt,
    @Schema(description = "결제 응답 시각", example = "2026-05-10T18:16:00+09:00")
        OffsetDateTime paymentRespondedAt,
    @Schema(description = "티켓 번호", example = "tk_123") String ticketNumber,
    @Schema(description = "티켓 상태", example = "ISSUED") String ticketStatus,
    @Schema(description = "티켓 발권 시각", example = "2026-05-10T18:16:10+09:00")
        OffsetDateTime ticketIssuedAt,
    @Schema(description = "티켓 검표 시각", example = "2026-05-10T18:28:00+09:00")
        OffsetDateTime ticketCheckedInAt,
    @Schema(description = "취소/환불 가능 여부", example = "true") boolean refundable,
    @Schema(description = "취소/환불 가능 시각", example = "2026-05-10T18:00:00+09:00")
        OffsetDateTime refundableUntil,
    @Schema(description = "현재 상태에 대한 사용자 안내 문구", example = "티켓 상세에서 QR을 확인할 수 있습니다.")
        String actionMessage,
    @Schema(description = "예매 타임라인") List<BookingHistoryTimelineItemDto> timeline) {

  public BookingHistoryItemResponseDto(
      Long reservationId,
      String bookingStatus,
      Long gameId,
      String stadiumName,
      String homeTeam,
      String awayTeam,
      OffsetDateTime startsAt,
      Long seatId,
      String section,
      String rowLabel,
      Integer seatNumber,
      String seatGrade,
      Integer price,
      String reservationStatus,
      OffsetDateTime holdExpiresAt,
      LocalDateTime reservedAt,
      String paymentRequestId,
      String paymentStatus,
      Integer paymentAmount,
      OffsetDateTime paymentRequestedAt,
      OffsetDateTime paymentRespondedAt,
      String ticketNumber,
      String ticketStatus,
      OffsetDateTime ticketIssuedAt,
      OffsetDateTime ticketCheckedInAt,
      boolean refundable,
      OffsetDateTime refundableUntil,
      String actionMessage,
      List<BookingHistoryTimelineItemDto> timeline) {
    this(
        reservationId,
        bookingStatus,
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
        seatGrade,
        price,
        "ONLINE",
        "일반 예매",
        "온라인 예매로 발급된 티켓입니다.",
        paymentAmount == null ? "결제 정보 없음" : "결제 완료 " + String.format("%,d원", paymentAmount),
        reservationStatus,
        holdExpiresAt,
        reservedAt,
        paymentRequestId,
        paymentStatus,
        paymentAmount,
        paymentRequestedAt,
        paymentRespondedAt,
        ticketNumber,
        ticketStatus,
        ticketIssuedAt,
        ticketCheckedInAt,
        refundable,
        refundableUntil,
        actionMessage,
        timeline);
  }
}
