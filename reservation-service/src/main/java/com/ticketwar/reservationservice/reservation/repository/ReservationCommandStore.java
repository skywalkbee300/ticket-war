package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotUpsertRequestDto;
import java.time.OffsetDateTime;
import java.util.Optional;

public interface ReservationCommandStore {

  Optional<ReservationRecord> findById(Long reservationId);

  Optional<ReservationRecord> findByIdForUpdate(Long reservationId);

  ReservationRecord upsertSnapshot(
      ReservationSnapshotUpsertRequestDto request, OffsetDateTime syncedAt);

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
