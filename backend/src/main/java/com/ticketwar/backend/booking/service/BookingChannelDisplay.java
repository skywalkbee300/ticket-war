package com.ticketwar.backend.booking.service;

import com.ticketwar.backend.booking.entity.BookingChannel;

public final class BookingChannelDisplay {

  private BookingChannelDisplay() {}

  public static String label(BookingChannel channel) {
    return switch (normalize(channel)) {
      case ONLINE -> "일반 예매";
      case BOX_OFFICE -> "현장 발권";
      case SEASON_TICKET -> "시즌권";
      case INVITATION -> "초청 티켓";
      case ADMIN_HOLD -> "운영 보류";
      case GROUP_BOOKING -> "단체 예매";
      case RESALE -> "취소표 예매";
    };
  }

  public static String guide(BookingChannel channel) {
    return switch (normalize(channel)) {
      case ONLINE -> "온라인 예매로 발급된 티켓입니다.";
      case BOX_OFFICE -> "현장에서 발권된 티켓입니다.";
      case SEASON_TICKET -> "시즌권 혜택으로 발급된 티켓입니다.";
      case INVITATION -> "구단 초청으로 발급된 티켓입니다.";
      case ADMIN_HOLD -> "운영 목적으로 임시 확보된 좌석입니다.";
      case GROUP_BOOKING -> "단체 예매로 발급된 티켓입니다.";
      case RESALE -> "취소표 예매로 발급된 티켓입니다.";
    };
  }

  public static String paymentDisplayText(BookingChannel channel, Integer amount) {
    return switch (normalize(channel)) {
      case SEASON_TICKET -> "시즌권 발급";
      case INVITATION -> "초청 발급";
      case BOX_OFFICE -> "현장 결제 완료";
      case GROUP_BOOKING -> "단체 예매 처리 완료";
      case ADMIN_HOLD -> "결제 없음";
      case ONLINE, RESALE -> amount == null ? "결제 정보 없음" : "결제 완료 " + formatAmount(amount);
    };
  }

  private static BookingChannel normalize(BookingChannel channel) {
    return channel == null ? BookingChannel.ONLINE : channel;
  }

  private static String formatAmount(Integer amount) {
    return String.format("%,d원", amount);
  }
}
