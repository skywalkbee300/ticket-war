package com.ticketwar.backend.integration.reportingservice.outbox;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportingProjectionOutboxRepository
    extends JpaRepository<ReportingProjectionOutbox, Long> {

  @Query(
      """
      select item.id
      from ReportingProjectionOutbox item
      where item.status in :statuses
        and (item.nextRetryAt is null or item.nextRetryAt <= :now)
      order by item.createdAt asc, item.id asc
      """)
  List<Long> findDueIds(
      @Param("statuses") Collection<ReportingProjectionOutboxStatus> statuses,
      @Param("now") OffsetDateTime now,
      Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select item from ReportingProjectionOutbox item where item.id = :id")
  Optional<ReportingProjectionOutbox> findByIdForUpdate(@Param("id") Long id);

  @Modifying
  @Query(
      """
      update ReportingProjectionOutbox item
      set item.status = :failedStatus,
          item.nextRetryAt = :now,
          item.lastError = :reason,
          item.updatedAt = :now
      where item.status = :processingStatus
        and item.updatedAt < :staleBefore
      """)
  int recoverTimedOutProcessing(
      @Param("processingStatus") ReportingProjectionOutboxStatus processingStatus,
      @Param("failedStatus") ReportingProjectionOutboxStatus failedStatus,
      @Param("staleBefore") OffsetDateTime staleBefore,
      @Param("now") OffsetDateTime now,
      @Param("reason") String reason);
}
