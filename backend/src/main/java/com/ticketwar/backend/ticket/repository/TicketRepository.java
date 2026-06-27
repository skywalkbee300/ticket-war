package com.ticketwar.backend.ticket.repository;

import com.ticketwar.backend.ticket.entity.Ticket;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

  @Query(
      """
            select t
            from Ticket t
            join fetch t.reservation r
            join fetch t.payment p
            where r.id in :reservationIds
            order by t.id desc
            """)
  List<Ticket> findHistoryByReservationIds(@Param("reservationIds") List<Long> reservationIds);

  @Query(
      """
            select t
            from Ticket t
            join fetch t.reservation r
            join fetch r.game g
            join fetch r.seat s
            join fetch t.payment p
            where p.id = :paymentId
            """)
  Optional<Ticket> findByPaymentId(@Param("paymentId") Long paymentId);

  @Query(
      """
            select t
            from Ticket t
            join fetch t.reservation r
            join fetch r.game g
            join fetch r.seat s
            join fetch t.payment p
            where coalesce(t.giftedToUserId, r.userId) = :userId
            order by t.issuedAt desc
            """)
  List<Ticket> findByUserId(@Param("userId") Long userId);

  @Query(
      """
            select t
            from Ticket t
            join fetch t.reservation r
            join fetch r.game g
            join fetch r.seat s
            join fetch t.payment p
            where t.ticketNumber = :ticketNumber
            """)
  Optional<Ticket> findByTicketNumber(@Param("ticketNumber") String ticketNumber);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select t
            from Ticket t
            join fetch t.reservation r
            join fetch r.game g
            join fetch r.seat s
            join fetch t.payment p
            where t.ticketNumber = :ticketNumber
            """)
  Optional<Ticket> findByTicketNumberForUpdate(@Param("ticketNumber") String ticketNumber);
}
