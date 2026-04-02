package com.ticketwar.backend.reservation.repository;

import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
            select count(r)
            from Reservation r
            where r.userId = :userId
              and r.status in :statuses
              and r.holdExpiresAt > :now
            """)
    long countActiveHoldsByUserId(
            @Param("userId") Long userId,
            @Param("statuses") List<ReservationStatus> statuses,
            @Param("now") OffsetDateTime now
    );

    @Query("""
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
            @Param("now") OffsetDateTime now
    );

    @Query("""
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
            @Param("now") OffsetDateTime now
    );

    @Query("""
            select r
            from Reservation r
            where r.status in :statuses
              and r.holdExpiresAt <= :now
            """)
    List<Reservation> findExpiredReservations(
            @Param("statuses") List<ReservationStatus> statuses,
            @Param("now") OffsetDateTime now
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r
            from Reservation r
            join fetch r.seat s
            join fetch r.game g
            where r.id = :reservationId
            """)
    Optional<Reservation> findByIdForUpdate(@Param("reservationId") Long reservationId);
}
