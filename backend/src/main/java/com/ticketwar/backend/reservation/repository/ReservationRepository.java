package com.ticketwar.backend.reservation.repository;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

  @Query(
      """
            select r
            from Reservation r
            join fetch r.game g
            join fetch r.seat s
            where r.userId = :userId
            order by r.id desc
            """)
  List<Reservation> findHistoryByUserId(@Param("userId") Long userId);

  @Query(
      """
            select r
            from Reservation r
            join fetch r.game g
            join fetch r.seat s
            where r.id = :reservationId
            """)
  Optional<Reservation> findByIdWithGameAndSeat(@Param("reservationId") Long reservationId);

  @Query(
      """
            select distinct r.userId
            from Reservation r
            where r.game.id = :gameId
              and r.status in :statuses
            order by r.userId
            """)
  List<Long> findDistinctUserIdsByGameIdAndStatuses(
      @Param("gameId") Long gameId, @Param("statuses") List<ReservationStatus> statuses);

  @Query(
      """
            select count(r)
            from Reservation r
            where r.userId = :userId
              and r.status in :statuses
              and r.holdExpiresAt > :now
            """)
  long countActiveHoldsByUserId(
      @Param("userId") Long userId,
      @Param("statuses") List<ReservationStatus> statuses,
      @Param("now") OffsetDateTime now);

  @Query(
      """
            select count(r)
            from Reservation r
            where r.userId = :userId
              and r.game.id = :gameId
              and (
                  (r.status in :holdStatuses and r.holdExpiresAt > :now)
                  or r.status = :confirmedStatus
              )
            """)
  long countTicketUsageByUserAndGame(
      @Param("userId") Long userId,
      @Param("gameId") Long gameId,
      @Param("holdStatuses") List<ReservationStatus> holdStatuses,
      @Param("confirmedStatus") ReservationStatus confirmedStatus,
      @Param("now") OffsetDateTime now);

  @Query(
      """
            select count(r) > 0
            from Reservation r
            where r.userId = :userId
              and upper(r.promotionCode) = upper(:promotionCode)
              and (
                  (r.status in :holdStatuses and r.holdExpiresAt > :now)
                  or r.status = :confirmedStatus
              )
            """)
  boolean existsPromotionUseByUser(
      @Param("userId") Long userId,
      @Param("promotionCode") String promotionCode,
      @Param("holdStatuses") List<ReservationStatus> holdStatuses,
      @Param("confirmedStatus") ReservationStatus confirmedStatus,
      @Param("now") OffsetDateTime now);

  @Query(
      """
            select r
            from Reservation r
            where r.seat.id = :seatId
              and r.status in :statuses
              and r.holdExpiresAt > :now
            order by r.id desc
            """)
  List<Reservation> findActiveSeatHolds(
      @Param("seatId") Long seatId,
      @Param("statuses") List<ReservationStatus> statuses,
      @Param("now") OffsetDateTime now);

  @Query(
      """
            select r
            from Reservation r
            where r.game.id = :gameId
              and r.status in :statuses
              and r.holdExpiresAt > :now
            order by r.id desc
            """)
  List<Reservation> findActiveGameHolds(
      @Param("gameId") Long gameId,
      @Param("statuses") List<ReservationStatus> statuses,
      @Param("now") OffsetDateTime now);

  @Query(
      """
            select r
            from Reservation r
            where r.status in :statuses
              and r.holdExpiresAt <= :now
            """)
  List<Reservation> findExpiredReservations(
      @Param("statuses") List<ReservationStatus> statuses, @Param("now") OffsetDateTime now);

  @Query(
      """
            select r.id
            from Reservation r
            where r.status in :statuses
              and r.holdExpiresAt <= :now
            order by r.id
            """)
  List<Long> findExpiredReservationIds(
      @Param("statuses") List<ReservationStatus> statuses,
      @Param("now") OffsetDateTime now,
      Pageable pageable);

  @Query(
      """
            select r.seat.id
            from Reservation r
            where r.id = :reservationId
            """)
  Optional<Long> findSeatIdByReservationId(@Param("reservationId") Long reservationId);

  @Query(
      """
            select count(r) > 0
            from Reservation r
            where r.game.id = :gameId
              and r.status in :statuses
            """)
  boolean existsByGameIdAndStatuses(
      @Param("gameId") Long gameId, @Param("statuses") List<ReservationStatus> statuses);

  @Query(
      """
            select count(r) > 0
            from Reservation r
            where r.seat.id = :seatId
              and r.status in :statuses
            """)
  boolean existsBySeatIdAndStatuses(
      @Param("seatId") Long seatId, @Param("statuses") List<ReservationStatus> statuses);

  @Query(
      """
            select r
            from Reservation r
            join fetch r.game g
            join fetch r.seat s
            where r.bookingChannel in :specialChannels
              and (:gameId is null or g.id = :gameId)
              and (:channel is null or r.bookingChannel = :channel)
              and (:status is null or r.status = :status)
              and (:userId is null or r.userId = :userId)
            order by r.id desc
            """)
  List<Reservation> findSpecialBookings(
      @Param("specialChannels") List<BookingChannel> specialChannels,
      @Param("gameId") Long gameId,
      @Param("channel") BookingChannel channel,
      @Param("status") ReservationStatus status,
      @Param("userId") Long userId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select r
            from Reservation r
            join fetch r.seat s
            join fetch r.game g
            where r.id = :reservationId
            """)
  Optional<Reservation> findByIdForUpdate(@Param("reservationId") Long reservationId);
}
