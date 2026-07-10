package com.ticketwar.backend.msa.event.consumer.dto;

import java.util.List;

public record DomainEventConsumerInboxListResponseDto(
    List<DomainEventConsumerInboxItemResponseDto> items,
    long totalElements,
    int totalPages,
    int page,
    int size) {}
