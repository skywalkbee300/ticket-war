package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class PaymentSeatEventAdapter implements PaymentSeatEventPort {

  private final SeatEventPublisher seatEventPublisher;

  public PaymentSeatEventAdapter(SeatEventPublisher seatEventPublisher) {
    this.seatEventPublisher = seatEventPublisher;
  }

  @Override
  public void publish(SeatStatusEvent event) {
    seatEventPublisher.publish(event);
  }
}
