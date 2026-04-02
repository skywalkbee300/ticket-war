package com.ticketwar.backend.reservation.repository;

import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    long countByUserIdAndStatusAndHoldExpiresAtAfter(Long userId, ReservationStatus status, OffsetDateTime now);

    Optional<Reservation> findFirstBySeatIdAndStatusAndHoldExpiresAtAfter(Long seatId, ReservationStatus status, OffsetDateTime now);

    @Query("""
            select r
            from Reservation r
            where r.status = :status
              and r.holdExpiresAt <= :now
            """)
    List<Reservation> findExpiredReservations(@Param("status") ReservationStatus status, @Param("now") OffsetDateTime now);
}
