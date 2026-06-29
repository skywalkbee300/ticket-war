package com.ticketwar.backend.ticket.entity;

import com.ticketwar.backend.booking.entity.BookingChannel;

public enum TicketDeliveryMethod {
  MOBILE_QR("모바일 QR", "모바일 QR로만 입장할 수 있습니다. 현장 종이 티켓 출력은 지원하지 않습니다."),
  PAPER_PICKUP("현장 종이 수령", "온라인 예매 후 현장에서 종이 티켓을 수령하는 방식입니다."),
  BOX_OFFICE_PAPER("현장 판매 종이 티켓", "매표소 현장 판매로 발급된 종이 티켓입니다.");

  private final String label;
  private final String guide;

  TicketDeliveryMethod(String label, String guide) {
    this.label = label;
    this.guide = guide;
  }

  public String getLabel() {
    return label;
  }

  public String getGuide() {
    return guide;
  }

  public boolean supportsMobileQr() {
    return this == MOBILE_QR;
  }

  public static TicketDeliveryMethod defaultFor(BookingChannel bookingChannel) {
    return bookingChannel == BookingChannel.BOX_OFFICE ? BOX_OFFICE_PAPER : MOBILE_QR;
  }
}
