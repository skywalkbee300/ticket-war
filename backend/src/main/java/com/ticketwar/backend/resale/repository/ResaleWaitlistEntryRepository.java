package com.ticketwar.backend.resale.repository;

import com.ticketwar.backend.resale.entity.ResaleWaitlistEntry;
import com.ticketwar.backend.resale.entity.ResaleWaitlistStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResaleWaitlistEntryRepository extends JpaRepository<ResaleWaitlistEntry, Long> {

  @Query(
      """
            select count(e) > 0
            from ResaleWaitlistEntry e
            where e.userId = :userId
              and e.game.id = :gameId
              and (
                  (:seatId is not null and e.seat.id = :seatId)
                  or (:seatId is null and e.seat is null)
              )
              and e.status in :statuses
            """)
  boolean existsActiveByUserAndScope(
      @Param("userId") Long userId,
      @Param("gameId") Long gameId,
      @Param("seatId") Long seatId,
      @Param("statuses") Collection<ResaleWaitlistStatus> statuses);

  @Query(
      """
            select e
            from ResaleWaitlistEntry e
            left join fetch e.seat s
            join fetch e.game g
            where e.userId = :userId
            order by e.id desc
            """)
  List<ResaleWaitlistEntry> findMyEntries(@Param("userId") Long userId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select e
            from ResaleWaitlistEntry e
            left join fetch e.seat entrySeat
            join fetch e.game g
            where g.id = :gameId
              and e.status = com.ticketwar.backend.resale.entity.ResaleWaitlistStatus.WAITING
              and (
                  entrySeat.id = :seatId
                  or (
                      entrySeat is null
                      and (e.preferredSection is null or e.preferredSection = :section)
                      and (e.preferredGrade is null or e.preferredGrade = :grade)
                  )
              )
            order by
              case when entrySeat.id = :seatId then 0 else 1 end,
              e.priorityScore desc,
              e.id asc
            """)
  List<ResaleWaitlistEntry> findNextWaitingForSeat(
      @Param("gameId") Long gameId,
      @Param("seatId") Long seatId,
      @Param("section") String section,
      @Param("grade") com.ticketwar.backend.game.entity.SeatGrade grade,
      Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
            select e
            from ResaleWaitlistEntry e
            left join fetch e.seat s
            join fetch e.game g
            where e.id = :entryId
            """)
  Optional<ResaleWaitlistEntry> findByIdForUpdate(@Param("entryId") Long entryId);

  @Query(
      """
            select e
            from ResaleWaitlistEntry e
            left join fetch e.seat s
            join fetch e.game g
            where e.id = :entryId
              and e.userId = :userId
            """)
  Optional<ResaleWaitlistEntry> findByIdAndUserId(
      @Param("entryId") Long entryId, @Param("userId") Long userId);
}
