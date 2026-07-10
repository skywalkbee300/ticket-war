package com.ticketwar.backend.msa.event.consumer;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DomainEventConsumerInboxRepository
    extends JpaRepository<DomainEventConsumerInbox, Long> {

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
          select i
          from DomainEventConsumerInbox i
          where i.eventId = :eventId
            and i.consumerName = :consumerName
          """)
  Optional<DomainEventConsumerInbox> findByEventIdAndConsumerNameForUpdate(
      @Param("eventId") String eventId, @Param("consumerName") String consumerName);

  @Query(
      """
          select i
          from DomainEventConsumerInbox i
          where (:status is null or i.status = :status)
            and (:consumerName is null or lower(i.consumerName) like lower(concat('%', :consumerName, '%')))
            and (:eventType is null or lower(i.eventType) like lower(concat('%', :eventType, '%')))
          order by i.updatedAt desc
          """)
  Page<DomainEventConsumerInbox> search(
      @Param("status") DomainEventConsumerInboxStatus status,
      @Param("consumerName") String consumerName,
      @Param("eventType") String eventType,
      Pageable pageable);
}
