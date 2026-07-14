package com.ticketwar.reservationservice.reservation.service;

import com.ticketwar.reservationservice.reservation.config.ReservationExpiryProperties;
import com.ticketwar.reservationservice.reservation.dto.ReservationOperationRequestDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = "app.reservation.expiry.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class ReservationHoldExpiryScheduler {

  private final ReservationCommandStore commandStore;
  private final ReservationOperationService operationService;
  private final ReservationExpiryProperties properties;
  private final Clock clock;

  public ReservationHoldExpiryScheduler(
      ReservationCommandStore commandStore,
      ReservationOperationService operationService,
      ReservationExpiryProperties properties,
      Clock clock) {
    this.commandStore = commandStore;
    this.operationService = operationService;
    this.properties = properties;
    this.clock = clock;
  }

  @Scheduled(fixedDelayString = "${app.reservation.expiry.fixed-delay-ms:5000}")
  public void expireExpiredHolds() {
    for (Long reservationId :
        commandStore.findExpiredHoldIds(OffsetDateTime.now(clock), properties.getBatchSize())) {
      operationService.expire(
          reservationId,
          new ReservationOperationRequestDto(
              null, "Reservation hold expired", "RESERVATION_EXPIRY_SCHEDULER"),
          "reservation-expiry");
    }
  }
}
