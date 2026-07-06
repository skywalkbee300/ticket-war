package com.ticketwar.reservationservice.reservation.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface ReservationCommandStore {

  Optional<ReservationRecord> findById(Long reservationId);

  Optional<ReservationRecord> findByIdForUpdate(Long reservationId);

  ReservationRecord updateReservation(Long reservationId, ReservationUpdateCommand command);

  void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      Long reservationId,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt);
}
