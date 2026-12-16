package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotUpsertRequestDto;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationCommandStore {

  Optional<ReservationRecord> findById(Long reservationId);

  Optional<ReservationRecord> findByIdForUpdate(Long reservationId);

  default java.util.Map<String, Object> findTicketDisplaySnapshot(Long seatId) {
    return java.util.Map.of();
  }

  default Optional<ReservationGamePaymentPolicy> findGamePaymentPolicy(Long gameId) {
    return Optional.empty();
  }

  default Optional<ReservationRecord> findActiveBySeatForUpdate(Long seatId, OffsetDateTime now) {
    throw new UnsupportedOperationException("Seat hold storage is not available.");
  }

  default List<SeatCatalogRecord> findSeatCatalogForUpdate(Long gameId, List<Long> seatIds) {
    throw new UnsupportedOperationException("Seat catalog storage is not available.");
  }

  default ReservationRecord insertHold(
      Long userId,
      Long gameId,
      Long seatId,
      OffsetDateTime holdExpiresAt,
      Integer priceSnapshot,
      String ticketType,
      String promotionCode,
      String deliveryMethod,
      OffsetDateTime createdAt) {
    throw new UnsupportedOperationException("Seat hold storage is not available.");
  }

  default long countActiveHoldsByUserId(Long userId, OffsetDateTime now) {
    throw new UnsupportedOperationException("Seat hold storage is not available.");
  }

  default List<Long> findExpiredHoldIds(OffsetDateTime now, int limit) {
    throw new UnsupportedOperationException("Reservation expiry storage is not available.");
  }

  ReservationRecord upsertSnapshot(
      ReservationSnapshotUpsertRequestDto request, OffsetDateTime syncedAt);

  ReservationRecord updateReservation(Long reservationId, ReservationUpdateCommand command);

  default void updateCheckoutOptions(
      Long reservationId, String ticketType, String deliveryMethod, OffsetDateTime updatedAt) {
    throw new UnsupportedOperationException("Checkout option storage is not available.");
  }

  void insertDomainEvent(
      String eventId,
      String eventType,
      int eventVersion,
      Long reservationId,
      String dedupeKey,
      String payloadJson,
      OffsetDateTime createdAt);
}
