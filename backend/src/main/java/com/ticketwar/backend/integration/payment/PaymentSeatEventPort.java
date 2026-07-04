package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.realtime.dto.SeatStatusEvent;

public interface PaymentSeatEventPort {

  void publish(SeatStatusEvent event);
}
