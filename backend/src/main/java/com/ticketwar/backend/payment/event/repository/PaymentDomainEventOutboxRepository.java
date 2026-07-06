package com.ticketwar.backend.payment.event.repository;

import com.ticketwar.backend.payment.event.entity.PaymentDomainEventOutbox;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventStatus;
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

public interface PaymentDomainEventOutboxRepository
    extends JpaRepository<PaymentDomainEventOutbox, Long> {

  boolean existsByDedupeKey(String dedupeKey);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
          select o
          from PaymentDomainEventOutbox o
          where o.id = :id
          """)
  Optional<PaymentDomainEventOutbox> findByIdForUpdate(@Param("id") Long id);

  @Query(
      """
          select o.id
          from PaymentDomainEventOutbox o
          where o.status in :statuses
            and (o.nextRetryAt is null or o.nextRetryAt <= :now)
          order by o.createdAt asc, o.id asc
          """)
  List<Long> findDueIds(
      @Param("statuses") Collection<PaymentDomainEventStatus> statuses,
      @Param("now") OffsetDateTime now,
      Pageable pageable);
}
