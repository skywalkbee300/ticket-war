package com.ticketwar.backend.msa.event.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class DomainEventConsumerInboxQueryServiceTest {

  @Mock private DomainEventConsumerInboxRepository inboxRepository;

  @Test
  void search_shouldReturnFailedInboxItemsWithSafePageSize() {
    DomainEventConsumerInboxQueryService service =
        new DomainEventConsumerInboxQueryService(inboxRepository);
    DomainEventConsumerInbox inbox =
        new DomainEventConsumerInbox(
            "evt-1",
            "payment.succeeded.v1",
            1,
            "payment:pay-1:succeeded:v1",
            "ticket",
            OffsetDateTime.parse("2026-07-10T00:00:00Z"));
    inbox.markFailed("ticket-service down", OffsetDateTime.parse("2026-07-10T00:01:00Z"));
    when(inboxRepository.search(
            eq(DomainEventConsumerInboxStatus.FAILED),
            eq("ticket"),
            eq("payment.succeeded.v1"),
            org.mockito.ArgumentMatchers.any(PageRequest.class)))
        .thenReturn(new PageImpl<>(List.of(inbox), PageRequest.of(0, 100), 1));

    var response =
        service.search(
            DomainEventConsumerInboxStatus.FAILED, " ticket ", " payment.succeeded.v1 ", -1, 999);

    assertThat(response.page()).isZero();
    assertThat(response.size()).isEqualTo(100);
    assertThat(response.totalElements()).isEqualTo(1);
    assertThat(response.items())
        .singleElement()
        .satisfies(
            item -> {
              assertThat(item.eventId()).isEqualTo("evt-1");
              assertThat(item.consumerName()).isEqualTo("ticket");
              assertThat(item.status()).isEqualTo(DomainEventConsumerInboxStatus.FAILED);
              assertThat(item.lastError()).isEqualTo("ticket-service down");
            });

    ArgumentCaptor<PageRequest> pageRequestCaptor = ArgumentCaptor.forClass(PageRequest.class);
    verify(inboxRepository)
        .search(
            eq(DomainEventConsumerInboxStatus.FAILED),
            eq("ticket"),
            eq("payment.succeeded.v1"),
            pageRequestCaptor.capture());
    assertThat(pageRequestCaptor.getValue().getPageNumber()).isZero();
    assertThat(pageRequestCaptor.getValue().getPageSize()).isEqualTo(100);
  }
}
