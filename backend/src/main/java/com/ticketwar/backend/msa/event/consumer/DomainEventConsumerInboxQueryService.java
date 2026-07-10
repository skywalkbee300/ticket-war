package com.ticketwar.backend.msa.event.consumer;

import com.ticketwar.backend.msa.event.consumer.dto.DomainEventConsumerInboxItemResponseDto;
import com.ticketwar.backend.msa.event.consumer.dto.DomainEventConsumerInboxListResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DomainEventConsumerInboxQueryService {

  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  private final DomainEventConsumerInboxRepository inboxRepository;

  public DomainEventConsumerInboxQueryService(DomainEventConsumerInboxRepository inboxRepository) {
    this.inboxRepository = inboxRepository;
  }

  @Transactional(readOnly = true)
  public DomainEventConsumerInboxListResponseDto search(
      DomainEventConsumerInboxStatus status,
      String consumerName,
      String eventType,
      int page,
      int size) {
    int safePage = Math.max(0, page);
    int safeSize = Math.min(Math.max(1, size <= 0 ? DEFAULT_SIZE : size), MAX_SIZE);
    Page<DomainEventConsumerInbox> result =
        inboxRepository.search(
            status,
            normalize(consumerName),
            normalize(eventType),
            PageRequest.of(safePage, safeSize));
    return new DomainEventConsumerInboxListResponseDto(
        result.getContent().stream().map(this::toItem).toList(),
        result.getTotalElements(),
        result.getTotalPages(),
        safePage,
        safeSize);
  }

  private DomainEventConsumerInboxItemResponseDto toItem(DomainEventConsumerInbox inbox) {
    return new DomainEventConsumerInboxItemResponseDto(
        inbox.getId(),
        inbox.getEventId(),
        inbox.getEventType(),
        inbox.getEventVersion(),
        inbox.getDedupeKey(),
        inbox.getConsumerName(),
        inbox.getStatus(),
        inbox.getLastError(),
        inbox.getCreatedAt(),
        inbox.getUpdatedAt(),
        inbox.getProcessedAt());
  }

  private String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
