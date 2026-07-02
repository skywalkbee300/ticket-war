package com.ticketwar.backend.ticket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.ticket.dto.AdminTicketCheckInStatsResponseDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.entity.TicketCheckInEvent;
import com.ticketwar.backend.ticket.entity.TicketCheckInResult;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import com.ticketwar.backend.ticket.repository.TicketCheckInEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class TicketCheckInEventServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-06-01T10:00:00Z"), ZoneId.of("UTC"));

  @Mock private TicketCheckInEventRepository ticketCheckInEventRepository;

  private TicketCheckInEventService service;

  @BeforeEach
  void setUp() {
    service = new TicketCheckInEventService(ticketCheckInEventRepository, FIXED_CLOCK);
  }

  @Test
  void recordSuccess_shouldPersistSuccessEvent() {
    TicketVerifyResponseDto response =
        new TicketVerifyResponseDto(
            "tk_1", true, "CHECKED_IN", 1L, 101L, "GATE-A", OffsetDateTime.now(FIXED_CLOCK));
    ArgumentCaptor<TicketCheckInEvent> captor = ArgumentCaptor.forClass(TicketCheckInEvent.class);

    service.recordSuccess(99L, response);

    verify(ticketCheckInEventRepository).save(captor.capture());
    TicketCheckInEvent saved = captor.getValue();
    assertEquals("tk_1", saved.getTicketNumber());
    assertEquals(99L, saved.getAdminId());
    assertEquals(TicketCheckInResult.SUCCESS, saved.getResult());
    assertEquals("GATE-A", saved.getGate());
  }

  @Test
  void recordFailure_shouldClassifyDuplicateCheckIn() {
    ArgumentCaptor<TicketCheckInEvent> captor = ArgumentCaptor.forClass(TicketCheckInEvent.class);
    BusinessException exception = new BusinessException(TicketErrorCode.TICKET_ALREADY_CHECKED_IN);

    service.recordFailure(77L, "GATE-B", exception);

    verify(ticketCheckInEventRepository).save(captor.capture());
    TicketCheckInEvent saved = captor.getValue();
    assertEquals(77L, saved.getAdminId());
    assertEquals("GATE-B", saved.getGate());
    assertEquals(TicketCheckInResult.DUPLICATE, saved.getResult());
    assertEquals("TICKET_ALREADY_CHECKED_IN", saved.getFailureCode());
  }

  @Test
  void getStats_shouldGroupByGateAndAdmin() {
    OffsetDateTime now = OffsetDateTime.now(FIXED_CLOCK);
    TicketCheckInEvent success =
        TicketCheckInEvent.create(
            "tk_1", 1L, 101L, "GATE-A", 11L, TicketCheckInResult.SUCCESS, null, "ok", now);
    TicketCheckInEvent failure =
        TicketCheckInEvent.create(
            null,
            null,
            null,
            "GATE-A",
            12L,
            TicketCheckInResult.FAILURE,
            "TICKET_QR_INVALID",
            "invalid",
            now);
    TicketCheckInEvent duplicate =
        TicketCheckInEvent.create(
            null,
            null,
            null,
            "GATE-B",
            11L,
            TicketCheckInResult.DUPLICATE,
            "TICKET_ALREADY_CHECKED_IN",
            "duplicate",
            now);
    when(ticketCheckInEventRepository.findByCheckedAtBetweenOrderByCheckedAtDescIdDesc(
            any(), any()))
        .thenReturn(List.of(success, failure, duplicate));
    when(ticketCheckInEventRepository.findByResultOrderByCheckedAtDescIdDesc(
            TicketCheckInResult.FAILURE, PageRequest.of(0, 50)))
        .thenReturn(List.of(failure));

    AdminTicketCheckInStatsResponseDto stats = service.getStats(null, now);

    assertEquals(3, stats.totalCount());
    assertEquals(1, stats.successCount());
    assertEquals(1, stats.failureCount());
    assertEquals(1, stats.duplicateCount());
    assertEquals(2, stats.gateStats().size());
    assertEquals(2, stats.adminStats().size());
    assertEquals(1, stats.recentFailures().size());
  }
}
