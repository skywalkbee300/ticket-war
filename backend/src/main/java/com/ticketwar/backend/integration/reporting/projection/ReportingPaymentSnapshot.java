package com.ticketwar.backend.integration.reporting.projection;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.SeatGrade;

public record ReportingPaymentSnapshot(
    String paymentRequestId,
    String providerTransactionId,
    ReportingPaymentStatus status,
    Integer amount,
    ReportingPaymentMethodType paymentMethodType,
    BookingChannel bookingChannel,
    Long gameId,
    SeatGrade seatGrade) {

  public boolean isSuccess() {
    return status == ReportingPaymentStatus.SUCCESS;
  }

  public boolean isCancelled() {
    return status == ReportingPaymentStatus.CANCELLED;
  }

  public boolean isReady() {
    return status == ReportingPaymentStatus.READY;
  }

  public boolean isFailed() {
    return status == ReportingPaymentStatus.FAILED;
  }

  public boolean isTimeout() {
    return status == ReportingPaymentStatus.TIMEOUT;
  }

  public boolean isFinalized() {
    return status != ReportingPaymentStatus.READY;
  }
}
