package com.ticketwar.backend.msa.event.consumer;

import java.util.Optional;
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
}
