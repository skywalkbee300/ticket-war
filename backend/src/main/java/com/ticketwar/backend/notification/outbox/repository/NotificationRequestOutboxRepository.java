package com.ticketwar.backend.notification.outbox.repository;

import com.ticketwar.backend.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestStatus;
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

public interface NotificationRequestOutboxRepository
    extends JpaRepository<NotificationRequestOutbox, Long> {

  boolean existsByDedupeKey(String dedupeKey);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
          select o
          from NotificationRequestOutbox o
          where o.id = :id
          """)
  Optional<NotificationRequestOutbox> findByIdForUpdate(@Param("id") Long id);

  @Query(
      """
          select o.id
          from NotificationRequestOutbox o
          where o.status in :statuses
            and (o.nextRetryAt is null or o.nextRetryAt <= :now)
          order by o.createdAt asc, o.id asc
          """)
  List<Long> findDueIds(
      @Param("statuses") Collection<NotificationRequestStatus> statuses,
      @Param("now") OffsetDateTime now,
      Pageable pageable);
}
