package com.ticketwar.backend.resale.repository;

import com.ticketwar.backend.resale.entity.ResaleOffer;
import com.ticketwar.backend.resale.entity.ResaleOfferStatus;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResaleOfferRepository extends JpaRepository<ResaleOffer, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select o
            from ResaleOffer o
            join fetch o.waitlistEntry e
            join fetch o.game g
            join fetch o.seat s
            where o.id = :offerId
            """)
  Optional<ResaleOffer> findByIdForUpdate(@Param("offerId") Long offerId);

  @Query(
      """
            select o
            from ResaleOffer o
            join fetch o.waitlistEntry e
            join fetch o.game g
            join fetch o.seat s
            where e.id in :entryIds
            order by o.id desc
            """)
  List<ResaleOffer> findByWaitlistEntryIds(@Param("entryIds") Collection<Long> entryIds);

  @Query(
      """
            select o.id
            from ResaleOffer o
            where o.status = :status
              and o.expiresAt <= :now
            order by o.id asc
            """)
  List<Long> findExpiredOfferIds(
      @Param("status") ResaleOfferStatus status,
      @Param("now") OffsetDateTime now,
      Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select o
            from ResaleOffer o
            join fetch o.waitlistEntry e
            join fetch o.game g
            join fetch o.seat s
            where o.reservation.id = :reservationId
              and o.status = com.ticketwar.backend.resale.entity.ResaleOfferStatus.ACCEPTED
            """)
  Optional<ResaleOffer> findAcceptedByReservationIdForUpdate(
      @Param("reservationId") Long reservationId);

  @Query(
      """
            select o
            from ResaleOffer o
            join fetch o.waitlistEntry e
            join fetch o.game g
            join fetch o.seat s
            where o.id = :offerId
              and o.userId = :userId
            """)
  Optional<ResaleOffer> findByIdAndUserId(
      @Param("offerId") Long offerId, @Param("userId") Long userId);
}
