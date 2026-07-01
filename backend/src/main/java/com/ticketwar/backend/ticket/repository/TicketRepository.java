package com.ticketwar.backend.ticket.repository;

import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketGiftStatus;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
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
            where coalesce(t.ownerUserId, r.userId) = :userId
              or (t.giftStatus = com.ticketwar.backend.ticket.entity.TicketGiftStatus.PENDING
                  and t.giftedToUserId = :userId)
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
            where (coalesce(t.ownerUserId, r.userId) = :userId
              or (t.giftStatus = com.ticketwar.backend.ticket.entity.TicketGiftStatus.PENDING
                  and t.giftedToUserId = :userId))
              and t.bookingChannel = com.ticketwar.backend.booking.entity.BookingChannel.SEASON_TICKET
            order by g.startsAt asc, t.id asc
            """)
  List<Ticket> findSeasonPassTicketsByUserId(@Param("userId") Long userId);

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

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select t
            from Ticket t
            join fetch t.reservation r
            join fetch r.game g
            join fetch r.seat s
            join fetch t.payment p
            where t.id = :id
            """)
  Optional<Ticket> findByIdForUpdate(@Param("id") Long id);

  @Query(
      """
            select t.id
            from Ticket t
            where t.giftStatus = :giftStatus
              and t.giftExpiresAt <= :now
            order by t.giftExpiresAt asc, t.id asc
            """)
  List<Long> findExpiredGiftRequestIds(
      @Param("giftStatus") TicketGiftStatus giftStatus,
      @Param("now") OffsetDateTime now,
      Pageable pageable);
}
